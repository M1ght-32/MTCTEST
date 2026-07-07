// src/main/java/com/m1ght/mtc/common/items/WireItem.java
// Полный файл с сохранением типа разъёма

package com.m1ght.mtc.common.items;

import com.m1ght.mtc.client.renderers.WireOverlayRenderer;
import com.m1ght.mtc.common.blockentities.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class WireItem extends Item {

    public WireItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level  = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        Player player = ctx.getPlayer();
        ItemStack stack = ctx.getItemInHand();

        if (player == null) return InteractionResult.PASS;

        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof ConnectableBlockEntity)) return InteractionResult.PASS;

        BlockState state = level.getBlockState(pos);
        if (!state.hasProperty(HorizontalDirectionalBlock.FACING)) return InteractionResult.PASS;

        Direction blockFacing = state.getValue(HorizontalDirectionalBlock.FACING);

        double hitX = ctx.getClickLocation().x - pos.getX();
        double hitY = ctx.getClickLocation().y - pos.getY();
        double hitZ = ctx.getClickLocation().z - pos.getZ();

        boolean onConnector = WireOverlayRenderer.isAimedAtConnector(
                be, blockFacing, hitX, hitY, hitZ
        );

        if (!onConnector) return InteractionResult.PASS;

        if (level.isClientSide()) return InteractionResult.SUCCESS;

        // Валидация
        if (be instanceof ComputerBlockEntity comp) comp.validateAllConnections();
        else if (be instanceof MonitorBlockEntity mon) mon.validateAllConnections();
        else ((ConnectableBlockEntity) be).validateConnection();

        // Определяем тип разъёма
        String connectorType = getClickedConnectorType(be, blockFacing, hitX, hitY, hitZ);

        CompoundTag tag = stack.getOrCreateTag();

        // Shift + ПКМ по разъёму — отменить выбор первого конца
        if (player.isShiftKeyDown() && tag.contains("FirstPos")) {
            tag.remove("FirstPos");
            tag.remove("FirstConnector");
            player.displayClientMessage(
                    Component.literal("§eConnection cancelled."), true);
            return InteractionResult.SUCCESS;
        }

        if (!tag.contains("FirstPos")) {
            setFirstEnd(tag, pos, connectorType);
            player.displayClientMessage(
                    Component.literal("§aFirst end set! Now click the second device."),
                    true
            );
            return InteractionResult.SUCCESS;
        }

        BlockPos firstPos = new BlockPos(
                tag.getInt("FirstX"),
                tag.getInt("FirstY"),
                tag.getInt("FirstZ")
        );

        // Если первый конец указывает на исчезнувший/невалидный блок —
        // не залипаем: начинаем новое соединение от текущего клика.
        BlockEntity firstBE = level.isLoaded(firstPos)
                ? level.getBlockEntity(firstPos) : null;
        if (!(firstBE instanceof ConnectableBlockEntity)) {
            setFirstEnd(tag, pos, connectorType);
            player.displayClientMessage(
                    Component.literal("§ePrevious end was lost. First end set here."),
                    true
            );
            return InteractionResult.SUCCESS;
        }

        // Клик по тому же блоку — отменяем выбор (а не ругаемся навсегда)
        if (firstPos.equals(pos)) {
            tag.remove("FirstPos");
            tag.remove("FirstConnector");
            player.displayClientMessage(
                    Component.literal("§eConnection cancelled."), true);
            return InteractionResult.SUCCESS;
        }

        // Слишком далеко — НЕ залипаем: переносим первый конец на текущий клик,
        // чтобы игрок мог продолжить соединение отсюда.
        if (firstPos.distSqr(pos) > 8) {
            setFirstEnd(tag, pos, connectorType);
            player.displayClientMessage(
                    Component.literal("§eToo far apart (max 2 blocks). First end moved here."),
                    true
            );
            return InteractionResult.SUCCESS;
        }

        boolean success = tryConnect(level, firstPos, pos, player);

        // Сбрасываем выбор первого конца в ЛЮБОМ случае после попытки соединения —
        // иначе при неудаче (несовместимо/занято) стейт залипал бы навсегда.
        tag.remove("FirstPos");
        tag.remove("FirstConnector");

        if (success && !player.isCreative()) {
            stack.shrink(1);
        }

        return success ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    // ============================================================
    // ЗАПИСЫВАЕМ ПЕРВЫЙ КОНЕЦ ПРОВОДА В NBT
    // ============================================================
    private void setFirstEnd(CompoundTag tag, BlockPos pos, String connectorType) {
        tag.putInt("FirstX", pos.getX());
        tag.putInt("FirstY", pos.getY());
        tag.putInt("FirstZ", pos.getZ());
        tag.putString("FirstPos", "set");
        tag.putString("FirstConnector", connectorType);
    }

    // ============================================================
    // ОПРЕДЕЛЯЕМ НА КАКОЙ РАЗЪЁМ КЛИКНУЛИ
    // ============================================================
    private String getClickedConnectorType(BlockEntity be, Direction facing,
                                           double hitX, double hitY, double hitZ) {
        if (be instanceof MonitorBlockEntity) {
            WireOverlayRenderer.ConnectorInfo[] connectors =
                    WireOverlayRenderer.getConnectors(be, facing);
            if (connectors != null && connectors.length == 2) {
                AABB leftBox = WireOverlayRenderer.getConnectorAABB(connectors[0], facing);
                if (leftBox.inflate(0.03).contains(hitX, hitY, hitZ)) {
                    return "MONITOR_COMPUTER";
                } else {
                    return "MONITOR_PERIPHERAL";
                }
            }
        }
        return "DEFAULT";
    }

    // ============================================================
    // ЛОГИКА СОЕДИНЕНИЯ
    // ============================================================
    private boolean tryConnect(Level level, BlockPos posA, BlockPos posB, Player player) {
        BlockEntity beA = level.getBlockEntity(posA);
        BlockEntity beB = level.getBlockEntity(posB);

        if (beA == null || beB == null) return false;

        if (beA instanceof ComputerBlockEntity c) c.validateAllConnections();
        else if (beA instanceof MonitorBlockEntity m) m.validateAllConnections();
        else ((ConnectableBlockEntity) beA).validateConnection();

        if (beB instanceof ComputerBlockEntity c) c.validateAllConnections();
        else if (beB instanceof MonitorBlockEntity m) m.validateAllConnections();
        else ((ConnectableBlockEntity) beB).validateConnection();

        // Компьютер ↔ Монитор
        if (beA instanceof ComputerBlockEntity comp && beB instanceof MonitorBlockEntity mon)
            return connectComputerMonitor(comp, mon, posA, posB, player);
        if (beA instanceof MonitorBlockEntity mon && beB instanceof ComputerBlockEntity comp)
            return connectComputerMonitor(comp, mon, posB, posA, player);

        // Монитор ↔ Клавиатура
        if (beA instanceof MonitorBlockEntity mon && beB instanceof KeyboardBlockEntity kb)
            return connectMonitorKeyboard(mon, kb, posA, posB, player);
        if (beA instanceof KeyboardBlockEntity kb && beB instanceof MonitorBlockEntity mon)
            return connectMonitorKeyboard(mon, kb, posB, posA, player);

        // Монитор ↔ Мышь
        if (beA instanceof MonitorBlockEntity mon && beB instanceof MouseBlockEntity mouse)
            return connectMonitorMouse(mon, mouse, posA, posB, player);
        if (beA instanceof MouseBlockEntity mouse && beB instanceof MonitorBlockEntity mon)
            return connectMonitorMouse(mon, mouse, posB, posA, player);

        player.displayClientMessage(
                Component.literal("§cThese devices cannot be connected!"), true);
        return false;
    }

    private boolean connectComputerMonitor(ComputerBlockEntity comp, MonitorBlockEntity mon,
                                           BlockPos compPos, BlockPos monPos, Player player) {
        if (comp.hasMonitor()) {
            player.displayClientMessage(Component.literal("§cComputer already has a monitor!"), true);
            return false;
        }
        if (mon.isConnected()) {
            player.displayClientMessage(Component.literal("§cMonitor already connected!"), true);
            return false;
        }
        comp.setMonitor(monPos);
        mon.connectTo(compPos);
        player.displayClientMessage(Component.literal("§aMonitor connected!"), true);
        return true;
    }

    private boolean connectMonitorKeyboard(MonitorBlockEntity mon, KeyboardBlockEntity kb,
                                           BlockPos monPos, BlockPos kbPos, Player player) {
        if (mon.getKeyboardPos() != null) {
            player.displayClientMessage(Component.literal("§cMonitor already has a keyboard!"), true);
            return false;
        }
        if (kb.isConnected()) {
            player.displayClientMessage(Component.literal("§cKeyboard already connected!"), true);
            return false;
        }
        mon.setKeyboard(kbPos);
        kb.connectTo(monPos);
        player.displayClientMessage(Component.literal("§aKeyboard connected!"), true);
        return true;
    }

    private boolean connectMonitorMouse(MonitorBlockEntity mon, MouseBlockEntity mouse,
                                        BlockPos monPos, BlockPos mousePos, Player player) {
        if (mon.getMousePos() != null) {
            player.displayClientMessage(Component.literal("§cMonitor already has a mouse!"), true);
            return false;
        }
        if (mouse.isConnected()) {
            player.displayClientMessage(Component.literal("§cMouse already connected!"), true);
            return false;
        }
        mon.setMouse(mousePos);
        mouse.connectTo(monPos);
        player.displayClientMessage(Component.literal("§aMouse connected!"), true);
        return true;
    }
}
