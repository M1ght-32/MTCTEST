// src/main/java/com/m1ght/mtc/client/DesktopObserverCache.java

package com.m1ght.mtc.client;

import com.m1ght.mtc.client.gui.screens.DesktopScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.HashMap;
import java.util.Map;

/**
 * Клиентский кеш «наблюдательных» рабочих столов.
 *
 * Для компьютеров, которые игрок НЕ открыл сам, но видит на мониторе, хранит
 * экран, собранный из общего серверного состояния. Сервер шлёт состояние с
 * версией; при смене версии экран пересобирается. Так все игроки видят на
 * мониторе один и тот же рабочий стол (общий, real-time).
 */
@OnlyIn(Dist.CLIENT)
public final class DesktopObserverCache {

    private DesktopObserverCache() {}

    private static class Observer {
        DesktopScreen screen;
        int version = -1;
        CompoundTag state = new CompoundTag();
    }

    private static final Map<BlockPos, Observer> observers = new HashMap<>();

    /**
     * Принять состояние с сервера. Если версия новее — обновляем экран-наблюдатель.
     */
    public static void accept(BlockPos computerPos, int version, CompoundTag state) {
        // Пустое состояние (без окон) = компьютер выключен/сброшен → гасим экран
        if (state == null || !state.contains("Windows")) {
            observers.remove(computerPos);
            com.m1ght.mtc.client.renderers.ScreenTextureManager.remove(computerPos);
            return;
        }

        Observer obs = observers.computeIfAbsent(computerPos, p -> new Observer());
        if (version <= obs.version) return; // не новее — игнор
        obs.version = version;
        obs.state   = state;

        if (obs.screen == null) {
            obs.screen = buildObserverScreen(computerPos, state);
        } else {
            // Обновляем уже построенный экран новым общим состоянием
            obs.screen.applyObserverState(state);
        }
    }

    // Собирает наблюдательный (view-only) экран из общего состояния
    private static DesktopScreen buildObserverScreen(BlockPos computerPos,
                                                     CompoundTag state) {
        Minecraft mc = Minecraft.getInstance();
        String username = mc.player != null ? mc.player.getName().getString() : "user";

        DesktopScreen s = new DesktopScreen(username, true, true, computerPos);
        s.setObserverState(state);
        s.setForcedVirtual(true); // наблюдательный экран — фикс. виртуальный размер

        s.init(mc,
                com.m1ght.mtc.client.renderers.ScreenTextureManager.VIRTUAL_W,
                com.m1ght.mtc.client.renderers.ScreenTextureManager.VIRTUAL_H);
        return s;
    }

    // Все наблюдательные экраны (для тика)
    public static java.util.Collection<DesktopScreen> allScreens() {
        java.util.List<DesktopScreen> list = new java.util.ArrayList<>();
        for (Observer o : observers.values()) {
            if (o.screen != null) list.add(o.screen);
        }
        return list;
    }

    // Наблюдательные экраны по позиции ПК (для рендера в текстуру)
    public static Map<BlockPos, DesktopScreen> allScreensByPos() {
        Map<BlockPos, DesktopScreen> map = new HashMap<>();
        for (Map.Entry<BlockPos, Observer> e : observers.entrySet()) {
            if (e.getValue().screen != null) map.put(e.getKey(), e.getValue().screen);
        }
        return map;
    }

    public static boolean has(BlockPos computerPos) {
        return observers.containsKey(computerPos)
                || DesktopSessionCache.has(computerPos);
    }

    public static void remove(BlockPos computerPos) {
        observers.remove(computerPos);
    }

    public static void clearAll() {
        observers.clear();
    }
}
