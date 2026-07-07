package com.m1ght.mtc.common.registry;

import com.m1ght.mtc.MTC;
import com.m1ght.mtc.common.blocks.ComputerBlock;
import com.m1ght.mtc.common.blocks.KeyboardBlock;
import com.m1ght.mtc.common.blocks.MonitorBlock;
import com.m1ght.mtc.common.blocks.MouseBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class MTCBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, MTC.MOD_ID);

    public static final RegistryObject<Block> MONITOR = BLOCKS.register("monitor",
            () -> new MonitorBlock(BlockBehaviour.Properties.of()
                    .strength(1.5F)
                    .noOcclusion()
                    .isViewBlocking((s, l, p) -> false)
                    .isSuffocating((s, l, p) -> false)
            )
    );

    public static final RegistryObject<Block> COMPUTER = BLOCKS.register("computer",
            () -> new ComputerBlock(BlockBehaviour.Properties.of()
                    .strength(2.0F)
                    .noOcclusion()
                    .isViewBlocking((s, l, p) -> false)
                    .isSuffocating((s, l, p) -> false)
            )
    );

    public static final RegistryObject<Block> KEYBOARD = BLOCKS.register("keyboard",
            () -> new KeyboardBlock(BlockBehaviour.Properties.of()
                    .strength(1.0F)
                    .noOcclusion()
                    .isViewBlocking((s, l, p) -> false)
                    .isSuffocating((s, l, p) -> false)
            )
    );

    public static final RegistryObject<Block> MOUSE = BLOCKS.register("mouse",
            () -> new MouseBlock(BlockBehaviour.Properties.of()
                    .strength(1.0F)
                    .noOcclusion()
                    .isViewBlocking((s, l, p) -> false)
                    .isSuffocating((s, l, p) -> false)
            )
    );
}