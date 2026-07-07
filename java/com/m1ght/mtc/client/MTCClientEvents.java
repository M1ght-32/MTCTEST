// src/main/java/com/m1ght/mtc/client/MTCClientEvents.java

package com.m1ght.mtc.client;

import com.m1ght.mtc.client.gui.screens.DesktopScreen;
import com.m1ght.mtc.client.renderers.ScreenTextureManager;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Map;

/**
 * Клиентские события MTC.
 *  - Тикает все сессии компьютеров (чтобы экран «жил»: мигал курсор и т.п.)
 *    даже когда игрок не открыл GUI.
 *  - Рендерит экраны сессий в их текстуры каждый кадр.
 *  - Чистит кеши при выходе из мира.
 */
@OnlyIn(Dist.CLIENT)
public class MTCClientEvents {

    // Тик всех сессий — раз в игровой тик
    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        for (Map.Entry<BlockPos, DesktopScreen> e
                : DesktopSessionCache.all().entrySet()) {
            // Если эта сессия открыта на весь экран — её тикает сам Minecraft
            if (mc.screen == e.getValue()) continue;
            try {
                e.getValue().tick();
            } catch (Exception ignored) {}
        }
        // Тикаем наблюдательные экраны (общие столы других игроков — мигание курсора)
        for (DesktopScreen obs : DesktopObserverCache.allScreens()) {
            try { obs.tick(); } catch (Exception ignored) {}
        }
    }

    // Рендер экранов сессий в текстуры — каждый кадр перед отрисовкой мира
    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        float pt = event.renderTickTime;
        for (Map.Entry<BlockPos, DesktopScreen> e
                : DesktopSessionCache.all().entrySet()) {
            // Открытую на весь экран сессию в текстуру не дублируем
            if (mc.screen == e.getValue()) continue;
            ScreenTextureManager.renderToTexture(e.getKey(), e.getValue(), pt);
        }
        // Наблюдательные экраны (ПК, что мы не открывали) — общий стол других
        for (Map.Entry<BlockPos, DesktopScreen> e
                : DesktopObserverCache.allScreensByPos().entrySet()) {
            if (DesktopSessionCache.has(e.getKey())) continue; // своя сессия главнее
            ScreenTextureManager.renderToTexture(e.getKey(), e.getValue(), pt);
        }
    }

    // Игрок вышел из мира/сервера — сбрасываем кеши и возвращаем масштаб GUI
    @SubscribeEvent
    public void onLoggedOut(ClientPlayerNetworkEvent.LoggingOut event) {
        DesktopSessionCache.clearAll();
        DesktopObserverCache.clearAll();
        ScreenTextureManager.clearAll();
        ConnectableRegistry.clearAll();
        GuiScaleManager.restore();
    }
}
