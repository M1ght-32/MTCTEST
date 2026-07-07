package com.m1ght.mtc.common.blockentities;

import com.m1ght.mtc.common.registry.MTCBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class MonitorBlockEntity extends ConnectableBlockEntity {

    @Nullable private BlockPos keyboardPos = null;
    @Nullable private BlockPos mousePos    = null;

    public MonitorBlockEntity(BlockPos pos, BlockState state) {
        super(MTCBlockEntities.MONITOR_BE.get(), pos, state);
    }

    @Override
    protected boolean isValidConnection(@Nullable BlockEntity be) {
        return be instanceof ComputerBlockEntity;
    }

    public @Nullable BlockPos getKeyboardPos() { return keyboardPos; }
    public @Nullable BlockPos getMousePos()    { return mousePos; }

    public void setKeyboard(BlockPos pos) {
        this.keyboardPos = pos;
        setChanged();
        sync();
    }

    public void disconnectKeyboard() {
        this.keyboardPos = null;
        setChanged();
        sync();
    }

    public void setMouse(BlockPos pos) {
        this.mousePos = pos;
        setChanged();
        sync();
    }

    public void disconnectMouse() {
        this.mousePos = null;
        setChanged();
        sync();
    }

    /**
     * Проверяет все соединения монитора.
     * Вызывать перед любым взаимодействием.
     */
    public void validateAllConnections() {
        if (level == null) return;
        // Валидация меняет состояние — только на сервере (избегаем рассинхрона с клиентом)
        if (level.isClientSide()) return;

        // Проверка компьютера
        validateConnection();

        // Проверка клавиатуры — пропускаем независимо, если чанк не загружен
        if (keyboardPos != null && level.isLoaded(keyboardPos)) {
            BlockEntity be = level.getBlockEntity(keyboardPos);
            if (!(be instanceof KeyboardBlockEntity)) {
                disconnectKeyboard();
            }
        }

        // Проверка мыши — пропускаем независимо, если чанк не загружен
        if (mousePos != null && level.isLoaded(mousePos)) {
            BlockEntity be = level.getBlockEntity(mousePos);
            if (!(be instanceof MouseBlockEntity)) {
                disconnectMouse();
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);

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
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);

        if (tag.contains("KeyboardX")) {
            keyboardPos = new BlockPos(
                    tag.getInt("KeyboardX"),
                    tag.getInt("KeyboardY"),
                    tag.getInt("KeyboardZ")
            );
        } else {
            keyboardPos = null;
        }

        if (tag.contains("MouseX")) {
            mousePos = new BlockPos(
                    tag.getInt("MouseX"),
                    tag.getInt("MouseY"),
                    tag.getInt("MouseZ")
            );
        } else {
            mousePos = null;
        }
    }
}
