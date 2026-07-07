// src/main/java/com/m1ght/mtc/common/blocks/ComputerBlock.java

package com.m1ght.mtc.common.blocks;

import com.m1ght.mtc.client.renderers.WireOverlayRenderer;
import com.m1ght.mtc.common.blockentities.ComputerBlockEntity;
import com.m1ght.mtc.common.items.WireItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class ComputerBlock extends HorizontalDirectionalBlock implements EntityBlock {

    public static final BooleanProperty POWERED =
            BooleanProperty.create("powered");

    private static final VoxelShape SHAPE_NS =
            Block.box(3, 0, 0, 13, 16, 16);
    private static final VoxelShape SHAPE_EW =
            Block.box(0, 0, 3, 16, 16, 13);

    public ComputerBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(
                this.stateDefinition.any()
                        .setValue(FACING, Direction.NORTH)
                        .setValue(POWERED, false)
        );
    }

    @Override
    protected void createBlockStateDefinition(
            StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, POWERED);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return this.defaultBlockState()
                .setValue(FACING, ctx.getHorizontalDirection().getOpposite())
                .setValue(POWERED, false);
    }

    @Override
    public InteractionResult use(BlockState state, Level level,
                                 BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }

        // Если держит провод — проверяем попал ли на квадратик
        // Если да — пропускаем, WireItem сам обработает
        if (player.getMainHandItem().getItem() instanceof WireItem) {
            BlockState blockState = level.getBlockState(pos);
            if (blockState.hasProperty(HorizontalDirectionalBlock.FACING)) {
                Direction blockFacing = blockState.getValue(HorizontalDirectionalBlock.FACING);

                double hitX = hit.getLocation().x - pos.getX();
                double hitY = hit.getLocation().y - pos.getY();
                double hitZ = hit.getLocation().z - pos.getZ();

                BlockEntity be = level.getBlockEntity(pos);
                if (be != null && WireOverlayRenderer.isAimedAtConnector(
                        be, blockFacing, hitX, hitY, hitZ)) {
                    // Попал на квадратик — пропускаем, WireItem обработает
                    return InteractionResult.PASS;
                }
            }
        }

        // Обычное взаимодействие — включаем/выключаем
        boolean nowPowered = !state.getValue(POWERED);
        level.setBlock(pos, state.setValue(POWERED, nowPowered), 3);

        if (level.getBlockEntity(pos) instanceof ComputerBlockEntity be) {
            be.setPowered(nowPowered);
        }

        if (!level.isClientSide()) {
            level.playSound(null, pos,
                    nowPowered
                            ? net.minecraft.sounds.SoundEvents.LEVER_CLICK
                            : net.minecraft.sounds.SoundEvents.LEVER_CLICK,
                    net.minecraft.sounds.SoundSource.BLOCKS,
                    0.5f, nowPowered ? 1.2f : 0.8f);
        }

        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level,
                               BlockPos pos, CollisionContext ctx) {
        return switch (state.getValue(FACING)) {
            case EAST, WEST -> SHAPE_EW;
            default         -> SHAPE_NS;
        };
    }

    @Override
    public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ComputerBlockEntity(pos, state);
    }
}