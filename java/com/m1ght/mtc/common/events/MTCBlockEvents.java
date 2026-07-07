package com.m1ght.mtc.common.events;

import com.m1ght.mtc.common.blockentities.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber
public class MTCBlockEvents {

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        Level level = (Level) event.getLevel();
        if (level.isClientSide()) return;

        BlockPos brokenPos = event.getPos();
        BlockEntity brokenBE = level.getBlockEntity(brokenPos);

        // ============================================================
        // СЛОМАЛИ КЛАВИАТУРУ — уведомляем монитор
        // ============================================================
        if (brokenBE instanceof KeyboardBlockEntity kb) {
            if (kb.isConnected()) {
                BlockPos monitorPos = kb.getConnectedPos();
                if (level.getBlockEntity(monitorPos) instanceof MonitorBlockEntity mon) {
                    mon.disconnectKeyboard();
                }
            }
        }

        // ============================================================
        // СЛОМАЛИ МЫШЬ — уведомляем монитор
        // ============================================================
        if (brokenBE instanceof MouseBlockEntity mouse) {
            if (mouse.isConnected()) {
                BlockPos monitorPos = mouse.getConnectedPos();
                if (level.getBlockEntity(monitorPos) instanceof MonitorBlockEntity mon) {
                    mon.disconnectMouse();
                }
            }
        }

        // ============================================================
        // СЛОМАЛИ МОНИТОР — уведомляем компьютер, клавиатуру и мышь
        // ============================================================
        if (brokenBE instanceof MonitorBlockEntity mon) {
            // Уведомляем компьютер
            if (mon.isConnected()) {
                BlockPos compPos = mon.getConnectedPos();
                if (level.getBlockEntity(compPos) instanceof ComputerBlockEntity comp) {
                    comp.disconnectMonitor();
                }
            }
            // Уведомляем клавиатуру
            if (mon.getKeyboardPos() != null) {
                BlockPos kbPos = mon.getKeyboardPos();
                if (level.getBlockEntity(kbPos) instanceof KeyboardBlockEntity kb) {
                    kb.disconnect();
                }
            }
            // Уведомляем мышь
            if (mon.getMousePos() != null) {
                BlockPos mousePos = mon.getMousePos();
                if (level.getBlockEntity(mousePos) instanceof MouseBlockEntity mouse) {
                    mouse.disconnect();
                }
            }
        }

        // ============================================================
        // СЛОМАЛИ КОМПЬЮТЕР — уведомляем монитор
        // ============================================================
        if (brokenBE instanceof ComputerBlockEntity comp) {
            if (comp.hasMonitor()) {
                BlockPos monPos = comp.getMonitorPos();
                if (level.getBlockEntity(monPos) instanceof MonitorBlockEntity mon) {
                    mon.disconnect();
                }
            }
        }
    }
}