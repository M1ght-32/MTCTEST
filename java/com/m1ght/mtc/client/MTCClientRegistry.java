// src/main/java/com/m1ght/mtc/client/MTCClientRegistry.java

package com.m1ght.mtc.client;

import com.m1ght.mtc.MTC;
import com.m1ght.mtc.client.renderers.MonitorRenderer;
import com.m1ght.mtc.common.registry.MTCBlockEntities;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Клиентская регистрация рендереров (на mod event bus).
 */
@Mod.EventBusSubscriber(modid = MTC.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.MOD)
public class MTCClientRegistry {

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        // BlockEntityRenderer монитора — рисует живой экран
        event.registerBlockEntityRenderer(
                MTCBlockEntities.MONITOR_BE.get(),
                MonitorRenderer::new);
    }
}
