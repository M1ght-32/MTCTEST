package com.m1ght.mtc.common.registry;

import com.m1ght.mtc.MTC;
import com.m1ght.mtc.common.blockentities.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class MTCBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MTC.MOD_ID);

    public static final RegistryObject<BlockEntityType<ComputerBlockEntity>> COMPUTER_BE =
            BLOCK_ENTITIES.register("computer_be",
                    () -> BlockEntityType.Builder
                            .of(ComputerBlockEntity::new,
                                    MTCBlocks.COMPUTER.get())
                            .build(null)
            );

    public static final RegistryObject<BlockEntityType<MonitorBlockEntity>> MONITOR_BE =
            BLOCK_ENTITIES.register("monitor_be",
                    () -> BlockEntityType.Builder
                            .of(MonitorBlockEntity::new,
                                    MTCBlocks.MONITOR.get())
                            .build(null)
            );

    public static final RegistryObject<BlockEntityType<KeyboardBlockEntity>> KEYBOARD_BE =
            BLOCK_ENTITIES.register("keyboard_be",
                    () -> BlockEntityType.Builder
                            .of(KeyboardBlockEntity::new,
                                    MTCBlocks.KEYBOARD.get())
                            .build(null)
            );

    public static final RegistryObject<BlockEntityType<MouseBlockEntity>> MOUSE_BE =
            BLOCK_ENTITIES.register("mouse_be",
                    () -> BlockEntityType.Builder
                            .of(MouseBlockEntity::new,
                                    MTCBlocks.MOUSE.get())
                            .build(null)
            );
}