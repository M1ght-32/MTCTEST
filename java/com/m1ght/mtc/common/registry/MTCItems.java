package com.m1ght.mtc.common.registry;

import com.m1ght.mtc.MTC;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import com.m1ght.mtc.common.items.WireItem;

public class MTCItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MTC.MOD_ID);

    public static final RegistryObject<Item> MONITOR = ITEMS.register("monitor",
            () -> new BlockItem(MTCBlocks.MONITOR.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> COMPUTER = ITEMS.register("computer",
            () -> new BlockItem(MTCBlocks.COMPUTER.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> KEYBOARD = ITEMS.register("keyboard",
            () -> new BlockItem(MTCBlocks.KEYBOARD.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> MOUSE = ITEMS.register("mouse",
            () -> new BlockItem(MTCBlocks.MOUSE.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> WIRE = ITEMS.register("wire",
            () -> new WireItem(new Item.Properties().stacksTo(16))
    );
}