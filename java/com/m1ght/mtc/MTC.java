package com.m1ght.mtc;

import com.m1ght.mtc.client.ClientSetup;
import com.m1ght.mtc.common.network.MTCNetwork;
import com.m1ght.mtc.common.registry.MTCBlockEntities;
import com.m1ght.mtc.common.registry.MTCBlocks;
import com.m1ght.mtc.common.registry.MTCItems;
import com.m1ght.mtc.common.registry.MTCMenus;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(MTC.MOD_ID)
public class MTC {

    public static final String MOD_ID = "mtc";

    public MTC() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

        MTCBlocks.BLOCKS.register(modBus);
        MTCItems.ITEMS.register(modBus);
        MTCBlockEntities.BLOCK_ENTITIES.register(modBus);
        MTCMenus.MENUS.register(modBus);

        modBus.addListener(this::commonSetup);
        modBus.addListener(this::clientSetup);

        MinecraftForge.EVENT_BUS.register(this);
        // MTCBlockEvents регистрируется автоматически через @Mod.EventBusSubscriber
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(MTCNetwork::register);
    }

    private void clientSetup(final FMLClientSetupEvent event) {
        event.enqueueWork(ClientSetup::init);
    }
}