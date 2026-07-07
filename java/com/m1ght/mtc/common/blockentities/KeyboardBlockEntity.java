package com.m1ght.mtc.common.blockentities;

import com.m1ght.mtc.common.registry.MTCBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class KeyboardBlockEntity extends ConnectableBlockEntity {

    public KeyboardBlockEntity(BlockPos pos, BlockState state) {
        super(MTCBlockEntities.KEYBOARD_BE.get(), pos, state);
    }

    @Override
    protected boolean isValidConnection(@Nullable BlockEntity be) {
        return be instanceof MonitorBlockEntity;
    }
}