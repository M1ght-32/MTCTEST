// src/main/java/com/m1ght/mtc/client/DesktopSessionCache.java

package com.m1ght.mtc.client;

import com.m1ght.mtc.client.gui.screens.DesktopScreen;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.HashMap;
import java.util.Map;

/**
 * Кеш «сессий» рабочего стола на КЛИЕНТЕ.
 *
 * Хранит уже открывавшиеся экраны компьютеров по позиции монитора-компьютера,
 * чтобы при повторном открытии вернуть тот же DesktopScreen со всеми окнами,
 * текстом и т.д. — а не создавать заново через boot/login.
 *
 * Это СЕССИОННОЕ сохранение: живёт, пока игрок в мире. При выходе из мира
 * кеш очищается (см. clearAll), сохранённые файлы при этом не теряются —
 * они лежат в файловой системе компьютера.
 */
@OnlyIn(Dist.CLIENT)
public final class DesktopSessionCache {

    private DesktopSessionCache() {}

    // Ключ — позиция КОМПЬЮТЕРА (не монитора), он уникален для сессии ПК
    private static final Map<BlockPos, DesktopScreen> sessions = new HashMap<>();

    // Есть ли активная сессия для этого компьютера
    public static boolean has(BlockPos computerPos) {
        return sessions.containsKey(computerPos);
    }

    public static DesktopScreen get(BlockPos computerPos) {
        return sessions.get(computerPos);
    }

    public static void put(BlockPos computerPos, DesktopScreen screen) {
        sessions.put(computerPos, screen);
    }

    public static void remove(BlockPos computerPos) {
        sessions.remove(computerPos);
    }

    // Все сессии — для тика и рендера экранов
    public static Map<BlockPos, DesktopScreen> all() {
        return sessions;
    }

    // Очистка всех сессий (при выходе из мира)
    public static void clearAll() {
        sessions.clear();
    }
}
