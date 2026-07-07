// src/main/java/com/m1ght/mtc/client/ConnectableRegistry.java

package com.m1ght.mtc.client;

import com.m1ght.mtc.common.blockentities.ConnectableBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Клиентский реестр загруженных компьютерных блоков (мониторы/компьютеры/периферия).
 *
 * Нужен, чтобы рендер проводов и разъёмов НЕ сканировал куб 33×33×33 каждый кадр
 * (это давало ~36k обращений getBlockEntity за кадр и роняло FPS). Блоки сами
 * регистрируются здесь при загрузке и снимаются при выгрузке — рендер идёт по
 * короткому списку.
 */
@OnlyIn(Dist.CLIENT)
public final class ConnectableRegistry {

    private ConnectableRegistry() {}

    private static final Map<BlockPos, ConnectableBlockEntity> loaded =
            new ConcurrentHashMap<>();

    public static void add(ConnectableBlockEntity be) {
        loaded.put(be.getBlockPos().immutable(), be);
    }

    public static void remove(ConnectableBlockEntity be) {
        loaded.remove(be.getBlockPos());
    }

    public static Collection<ConnectableBlockEntity> all() {
        return loaded.values();
    }

    public static void clearAll() {
        loaded.clear();
    }
}
