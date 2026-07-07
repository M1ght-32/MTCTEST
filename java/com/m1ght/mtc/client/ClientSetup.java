// src/main/java/com/m1ght/mtc/client/ClientSetup.java

package com.m1ght.mtc.client;

import com.m1ght.mtc.client.renderers.MonitorOutlineRenderer;
import com.m1ght.mtc.client.renderers.WireOverlayRenderer;
import com.m1ght.mtc.client.renderers.WireRenderer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class ClientSetup {

    public static void init() {
        MinecraftForge.EVENT_BUS.register(new WireOverlayRenderer());
        MinecraftForge.EVENT_BUS.register(new WireRenderer());
        MinecraftForge.EVENT_BUS.register(new MTCClientEvents());
        MinecraftForge.EVENT_BUS.register(new MonitorOutlineRenderer());
        MinecraftForge.EVENT_BUS.register(new AabbEditor());
    }
}
