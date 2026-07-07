// src/main/java/com/m1ght/mtc/common/blockentities/ComputerBlockEntity.java

package com.m1ght.mtc.common.blockentities;

import com.m1ght.mtc.common.filesystem.FileSystem;
import com.m1ght.mtc.common.registry.MTCBlockEntities;
import com.m1ght.mtc.server.data.InternetSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class ComputerBlockEntity extends ConnectableBlockEntity {

    // ============================================================
    // СОСТОЯНИЕ
    // ============================================================

    private boolean powered = false;

    // ============================================================
    // ПОДКЛЮЧЁННЫЕ УСТРОЙСТВА
    // ============================================================

    @Nullable private BlockPos monitorPos  = null;
    @Nullable private BlockPos keyboardPos = null;
    @Nullable private BlockPos mousePos    = null;

    // ============================================================
    // ФАЙЛОВАЯ СИСТЕМА
    // ============================================================

    // Файловая система хранится в NBT компьютера
    private FileSystem fileSystem = new FileSystem();

    // ============================================================
    // IP-АДРЕС (внутренний интернет)
    // ============================================================

    // Уникальный IP компьютера. Пустая строка = ещё не выдан.
    // Выдаётся лениво на сервере при первом запросе через InternetSystem.
    private String ip = "";

    // ============================================================
    // УЧЁТНАЯ ЗАПИСЬ (логин/пароль ЭТОГО компьютера)
    // ============================================================

    // Логин и пароль привязаны к КОМПЬЮТЕРУ (серверные данные), а не к игроку.
    // Пустой пароль = ещё не настроен (первый вход задаёт его).
    private String accountLogin    = "";
    private String accountPassword = "";

    // ============================================================
    // СОСТОЯНИЕ РАБОЧЕГО СТОЛА (сессия, переживающая рестарт)
    // ============================================================

    // Снимок открытых окон/состояния GUI. Пустой тег = чистый рабочий стол.
    private CompoundTag desktopState = new CompoundTag();

    // Версия состояния — увеличивается при каждом РЕАЛЬНОМ изменении.
    // Клиенты-наблюдатели по ней понимают, что нужно пересобрать свой экран.
    private int stateVersion = 0;

    // ============================================================
    // БЛОКИРОВКА (кто сейчас пользуется компьютером)
    // ============================================================

    // UUID игрока, который сейчас за компьютером. null = свободен.
    // Серверное состояние (authoritative), синхронизируется клиентам.
    @Nullable private java.util.UUID activeUser = null;

    // ============================================================
    // КОНСТРУКТОР
    // ============================================================

    public ComputerBlockEntity(BlockPos pos, BlockState state) {
        super(MTCBlockEntities.COMPUTER_BE.get(), pos, state);
    }

    // ============================================================
    // ФАЙЛОВАЯ СИСТЕМА
    // ============================================================

    public FileSystem getFileSystem() {
        return fileSystem;
    }

    // Устанавливает новую FileSystem (вызывается при получении пакета с клиента)
    public void setFileSystem(FileSystem fileSystem) {
        this.fileSystem = fileSystem;
    }

    // ============================================================
    // СОСТОЯНИЕ РАБОЧЕГО СТОЛА
    // ============================================================

    public CompoundTag getDesktopState() { return desktopState; }

    public int getStateVersion() { return stateVersion; }

    public void setDesktopState(CompoundTag state) {
        CompoundTag newState = state != null ? state : new CompoundTag();
        // Пропускаем, если ничего не изменилось — не плодим лишние рассылки
        if (newState.equals(this.desktopState)) return;

        this.desktopState = newState;
        this.stateVersion++;
        setChanged();
        // Рассылаем новое состояние всем игрокам, наблюдающим за этим ПК
        broadcastDesktopState();
    }

    // Только сервер: разослать состояние рабочего стола всем клиентам поблизости,
    // чтобы общий монитор у всех показывал одно и то же (общий рабочий стол).
    private void broadcastDesktopState() {
        if (level == null || level.isClientSide()) return;
        if (!(level instanceof net.minecraft.server.level.ServerLevel serverLevel)) return;

        com.m1ght.mtc.common.network.MTCNetwork.CHANNEL.send(
                net.minecraftforge.network.PacketDistributor.TRACKING_CHUNK.with(
                        () -> serverLevel.getChunkAt(worldPosition)),
                new com.m1ght.mtc.common.network.packets.DesktopStateSyncPacket(
                        worldPosition, stateVersion, desktopState));
    }

    // Установить состояние НАПРЯМУЮ (при загрузке из NBT), без рассылки
    public void setDesktopStateRaw(CompoundTag state, int version) {
        this.desktopState = state != null ? state : new CompoundTag();
        this.stateVersion = version;
    }

    // ============================================================
    // БЛОКИРОВКА
    // ============================================================

    @Nullable public java.util.UUID getActiveUser() { return activeUser; }

    public boolean isInUse() { return activeUser != null; }

    // Свободен для игрока? (свободен совсем, либо уже занят им же)
    public boolean isFreeFor(java.util.UUID player) {
        return activeUser == null || activeUser.equals(player);
    }

    // Пытается занять компьютер игроком. true — успех (или уже его).
    public boolean tryAcquire(java.util.UUID player) {
        if (activeUser != null && !activeUser.equals(player)) return false;
        activeUser = player;
        setChanged();
        sync();
        return true;
    }

    // Освобождает компьютер, если его держит этот игрок
    public void release(java.util.UUID player) {
        if (activeUser != null && activeUser.equals(player)) {
            activeUser = null;
            setChanged();
            sync();
        }
    }

    // Принудительно освободить (например при выходе игрока с сервера)
    public void forceRelease() {
        if (activeUser != null) {
            activeUser = null;
            setChanged();
            sync();
        }
    }

    // ============================================================
    // IP-АДРЕС
    // ============================================================

    public boolean hasIp() { return !ip.isEmpty(); }

    public String getIp() { return ip; }

    /**
     * Возвращает IP компьютера, выдавая новый при первом обращении.
     * Только сервер — выдача IP идёт через мировой InternetSystem.
     */
    public String getOrAllocateIp() {
        if (!ip.isEmpty()) return ip;
        if (level == null || level.isClientSide()) return ip;

        ip = InternetSystem.get(level).allocateIp();
        setChanged();
        sync();
        return ip;
    }

    // ============================================================
    // УЧЁТНАЯ ЗАПИСЬ
    // ============================================================

    // Пароль ещё не настроен (первый вход)?
    public boolean isAccountSetup() { return !accountPassword.isEmpty(); }

    public String getAccountLogin() { return accountLogin; }

    // Устанавливает логин/пароль при первой настройке (только сервер)
    public void setupAccount(String login, String password) {
        this.accountLogin    = login;
        this.accountPassword = password;
        setChanged();
        sync();
    }

    // Проверяет введённые логин/пароль
    public boolean checkAccount(String login, String password) {
        return accountLogin.equals(login) && accountPassword.equals(password);
    }

    // ============================================================
    // ВАЛИДАЦИЯ СОЕДИНЕНИЙ
    // ============================================================

    @Override
    protected boolean isValidConnection(@Nullable BlockEntity be) {
        return be instanceof MonitorBlockEntity;
    }

    public void validateAllConnections() {
        if (level == null) return;
        // Валидация меняет состояние — только на сервере (избегаем рассинхрона с клиентом)
        if (level.isClientSide()) return;

        // Каждую проверку пропускаем независимо: если блок в незагруженном чанке,
        // не трогаем его, но проверяем остальные устройства
        if (monitorPos != null && level.isLoaded(monitorPos)) {
            BlockEntity be = level.getBlockEntity(monitorPos);
            if (!(be instanceof MonitorBlockEntity)) {
                disconnectMonitor();
            }
        }

        if (keyboardPos != null && level.isLoaded(keyboardPos)) {
            BlockEntity be = level.getBlockEntity(keyboardPos);
            if (!(be instanceof KeyboardBlockEntity)) {
                disconnectKeyboard();
            }
        }

        if (mousePos != null && level.isLoaded(mousePos)) {
            BlockEntity be = level.getBlockEntity(mousePos);
            if (!(be instanceof MouseBlockEntity)) {
                disconnectMouse();
            }
        }
    }

    // ============================================================
    // СОСТОЯНИЕ ПИТАНИЯ
    // ============================================================

    public boolean isPowered() { return powered; }

    public void setPowered(boolean powered) {
        this.powered = powered;
        setChanged();
        sync();
    }

    // ============================================================
    // ГЕТТЕРЫ ПОДКЛЮЧЁННЫХ УСТРОЙСТВ
    // ============================================================

    public @Nullable BlockPos getMonitorPos()  { return monitorPos; }
    public @Nullable BlockPos getKeyboardPos() { return keyboardPos; }
    public @Nullable BlockPos getMousePos()    { return mousePos; }

    public boolean hasMonitor()  { return monitorPos != null; }
    public boolean hasKeyboard() { return keyboardPos != null; }
    public boolean hasMouse()    { return mousePos != null; }

    // ============================================================
    // ПОДКЛЮЧЕНИЕ УСТРОЙСТВ
    // ============================================================

    public void setMonitor(BlockPos pos) {
        this.monitorPos = pos;
        setChanged();
        sync();
    }

    public void setKeyboard(BlockPos pos) {
        this.keyboardPos = pos;
        setChanged();
        sync();
    }

    public void setMouse(BlockPos pos) {
        this.mousePos = pos;
        setChanged();
        sync();
    }

    // ============================================================
    // ОТКЛЮЧЕНИЕ УСТРОЙСТВ
    // ============================================================

    public void disconnectMonitor() {
        monitorPos = null;
        setChanged();
        sync();
    }

    public void disconnectKeyboard() {
        keyboardPos = null;
        setChanged();
        sync();
    }

    public void disconnectMouse() {
        mousePos = null;
        setChanged();
        sync();
    }

    // ============================================================
    // ПРОВЕРКИ
    // ============================================================

    public boolean canShowImage() {
        validateAllConnections();
        return powered && hasMonitor();
    }

    public boolean isFullyFunctional() {
        validateAllConnections();
        return powered && hasMonitor() && hasMouse() && hasKeyboard();
    }

    // ============================================================
    // NBT — сохранение и загрузка
    // ============================================================

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);

        tag.putBoolean("Powered", powered);

        if (monitorPos != null) {
            tag.putInt("MonitorX", monitorPos.getX());
            tag.putInt("MonitorY", monitorPos.getY());
            tag.putInt("MonitorZ", monitorPos.getZ());
        }
        if (keyboardPos != null) {
            tag.putInt("KeyboardX", keyboardPos.getX());
            tag.putInt("KeyboardY", keyboardPos.getY());
            tag.putInt("KeyboardZ", keyboardPos.getZ());
        }
        if (mousePos != null) {
            tag.putInt("MouseX", mousePos.getX());
            tag.putInt("MouseY", mousePos.getY());
            tag.putInt("MouseZ", mousePos.getZ());
        }

        // IP-адрес
        tag.putString("Ip", ip);
        tag.putString("AccLogin", accountLogin);
        tag.putString("AccPass", accountPassword);

        // Кто сейчас за компьютером (для синхронизации «занято» клиентам)
        if (activeUser != null) {
            tag.putUUID("ActiveUser", activeUser);
        }

        // Состояние рабочего стола (открытые окна и т.п.)
        tag.put("DesktopState", desktopState);
        tag.putInt("DesktopVersion", stateVersion);

        // Сохраняем файловую систему
        CompoundTag fsTag = fileSystem.toNBT();
        tag.put("FileSystem", fsTag);

    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);

        powered = tag.getBoolean("Powered");

        ip = tag.getString("Ip");
        accountLogin    = tag.getString("AccLogin");
        accountPassword = tag.getString("AccPass");

        activeUser = tag.hasUUID("ActiveUser") ? tag.getUUID("ActiveUser") : null;

        desktopState = tag.contains("DesktopState")
                ? tag.getCompound("DesktopState") : new CompoundTag();
        stateVersion = tag.getInt("DesktopVersion");

        monitorPos  = tag.contains("MonitorX")
                ? new BlockPos(tag.getInt("MonitorX"),
                tag.getInt("MonitorY"),
                tag.getInt("MonitorZ"))
                : null;
        keyboardPos = tag.contains("KeyboardX")
                ? new BlockPos(tag.getInt("KeyboardX"),
                tag.getInt("KeyboardY"),
                tag.getInt("KeyboardZ"))
                : null;
        mousePos    = tag.contains("MouseX")
                ? new BlockPos(tag.getInt("MouseX"),
                tag.getInt("MouseY"),
                tag.getInt("MouseZ"))
                : null;


        if (tag.contains("FileSystem")) {
            CompoundTag fsTag = tag.getCompound("FileSystem");
            fileSystem = FileSystem.fromNBT(fsTag);
        } else {
            fileSystem = new FileSystem();
        }
    }
}
