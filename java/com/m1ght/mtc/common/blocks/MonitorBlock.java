// src/main/java/com/m1ght/mtc/common/blocks/MonitorBlock.java

package com.m1ght.mtc.common.blocks;

import com.m1ght.mtc.client.MTCClientHooks;
import com.m1ght.mtc.client.renderers.WireOverlayRenderer;
import com.m1ght.mtc.common.blockentities.ComputerBlockEntity;
import com.m1ght.mtc.common.blockentities.MonitorBlockEntity;
import com.m1ght.mtc.common.items.WireItem;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Монитор — мультиблочная структура высотой 2 блока.
 *
 * Модель выше одного блока (0..19px), поэтому нижний блок держит BlockEntity и
 * рисует всю модель, а верхний блок нужен только чтобы захватить AABB верхней
 * «крышки» монитора. Сломав любую половину — ломаются обе.
 */
public class MonitorBlock extends HorizontalDirectionalBlock implements EntityBlock {

    // Половина структуры (нижняя/верхняя)
    public static final EnumProperty<DoubleBlockHalf> HALF =
            BlockStateProperties.DOUBLE_BLOCK_HALF;

    // ============================================================
    // ТОЧНЫЕ ФОРМЫ ПОД МОДЕЛЬ
    // ============================================================

    // Нижняя половина (y0..16): подставка + ножка + опора + корпус.
    private static final VoxelShape LOWER_SHAPE = Shapes.or(
            Block.box(2, 0, 2, 14, 1, 14),   // подставка
            Block.box(5, 1, 5, 11, 3, 11),   // ножка
            Block.box(2, 3, 2, 14, 5, 14),   // опора экрана
            Block.box(0, 5, 0, 16, 16, 16)   // корпус (до верха блока)
    );

    // Верхняя половина (модель y16..19 → блок y0..3): «крышка».
    private static final VoxelShape UPPER_NORTH = Block.box(0, 0, 0, 16, 3, 8);
    private static final VoxelShape UPPER_SOUTH = Block.box(0, 0, 8, 16, 3, 16);
    private static final VoxelShape UPPER_WEST  = Block.box(0, 0, 0, 8, 3, 16);
    private static final VoxelShape UPPER_EAST  = Block.box(8, 0, 0, 16, 3, 16);

    public MonitorBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(
                this.stateDefinition.any()
                        .setValue(FACING, Direction.NORTH)
                        .setValue(HALF, DoubleBlockHalf.LOWER)
        );
    }

    @Override
    protected void createBlockStateDefinition(
            StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF);
    }

    // ============================================================
    // РАЗМЕЩЕНИЕ / РАЗРУШЕНИЕ МУЛЬТИБЛОКА
    // ============================================================

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos pos = ctx.getClickedPos();
        // Нужно место под верхнюю половину
        if (pos.getY() >= ctx.getLevel().getMaxBuildHeight() - 1) return null;
        if (!ctx.getLevel().getBlockState(pos.above()).canBeReplaced(ctx)) return null;

        return this.defaultBlockState()
                .setValue(FACING, ctx.getHorizontalDirection().getOpposite())
                .setValue(HALF, DoubleBlockHalf.LOWER);
    }

    // Ставим верхнюю половину сразу после нижней
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                            @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide()) {
            level.setBlock(pos.above(),
                    state.setValue(HALF, DoubleBlockHalf.UPPER), 3);
        }
    }

    // Верхняя половина может стоять только над нижней
    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockState below = level.getBlockState(pos.below());
            return below.is(this)
                    && below.getValue(HALF) == DoubleBlockHalf.LOWER;
        }
        return true;
    }

    // Если партнёрская половина исчезла — ломаем и эту (без дюпа дропа)
    @Override
    public BlockState updateShape(BlockState state, Direction dir,
                                  BlockState neighborState, LevelAccessor level,
                                  BlockPos pos, BlockPos neighborPos) {
        DoubleBlockHalf half = state.getValue(HALF);
        Direction toPartner = (half == DoubleBlockHalf.LOWER)
                ? Direction.UP : Direction.DOWN;

        if (dir == toPartner) {
            boolean partnerOk = neighborState.is(this)
                    && neighborState.getValue(HALF) != half;
            if (!partnerOk) {
                return Blocks.AIR.defaultBlockState();
            }
        }
        return super.updateShape(state, dir, neighborState, level, pos, neighborPos);
    }

    // Ломая верхнюю половину в выживании — «ломаем» нижнюю (там дроп и BlockEntity),
    // чтобы предмет выпал один раз и корректно.
    @Override
    public void playerWillDestroy(Level level, BlockPos pos,
                                  BlockState state, Player player) {
        if (!level.isClientSide()
                && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockPos lowerPos = pos.below();
            BlockState lower = level.getBlockState(lowerPos);
            if (lower.is(this)
                    && lower.getValue(HALF) == DoubleBlockHalf.LOWER) {
                // Разрываем соединения монитора (BreakEvent для нижней не сработает,
                // т.к. мы убираем её через setBlock)
                cleanupConnections(level, lowerPos);
                // Заменяем нижнюю на воздух с эффектом разрушения; дроп даст loot lower
                level.setBlock(lowerPos, Blocks.AIR.defaultBlockState(), 35);
                level.levelEvent(player, 2001, lowerPos, Block.getId(lower));
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    // Разрывает соединения монитора (компьютер, клавиатура, мышь).
    // Дублирует логику MTCBlockEvents для случая, когда нижнюю половину
    // убирают не через BreakEvent.
    private void cleanupConnections(Level level, BlockPos monitorPos) {
        if (!(level.getBlockEntity(monitorPos) instanceof MonitorBlockEntity mon)) {
            return;
        }
        if (mon.isConnected()
                && level.getBlockEntity(mon.getConnectedPos())
                instanceof ComputerBlockEntity comp) {
            comp.disconnectMonitor();
        }
        if (mon.getKeyboardPos() != null
                && level.getBlockEntity(mon.getKeyboardPos())
                instanceof com.m1ght.mtc.common.blockentities.KeyboardBlockEntity kb) {
            kb.disconnect();
        }
        if (mon.getMousePos() != null
                && level.getBlockEntity(mon.getMousePos())
                instanceof com.m1ght.mtc.common.blockentities.MouseBlockEntity ms) {
            ms.disconnect();
        }
    }

    // ============================================================
    // ФОРМА / РЕНДЕР
    // ============================================================

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level,
                               BlockPos pos, CollisionContext ctx) {
        if (state.getValue(HALF) == DoubleBlockHalf.LOWER) {
            return LOWER_SHAPE;
        }
        // Верхняя половина — крышка зависит от направления монитора
        return switch (state.getValue(FACING)) {
            case SOUTH -> UPPER_SOUTH;
            case WEST  -> UPPER_WEST;
            case EAST  -> UPPER_EAST;
            default    -> UPPER_NORTH;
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
    public BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    // ============================================================
    // BLOCK ENTITY — только нижняя половина
    // ============================================================

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER
                ? new MonitorBlockEntity(pos, state) : null;
    }

    // ============================================================
    // ВЗАИМОДЕЙСТВИЕ
    // ============================================================

    @Override
    public InteractionResult use(BlockState state, Level level,
                                 BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;

        // Клик по верхней половине — перенаправляем на нижнюю (там BlockEntity)
        if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            pos = pos.below();
            state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof MonitorBlock)) {
                return InteractionResult.PASS;
            }
        }

        // Если держит провод и попал на квадратик — пропускаем
        if (player.getMainHandItem().getItem() instanceof WireItem) {
            if (state.hasProperty(HorizontalDirectionalBlock.FACING)) {
                Direction blockFacing = state.getValue(HorizontalDirectionalBlock.FACING);

                double hitX = hit.getLocation().x - pos.getX();
                double hitY = hit.getLocation().y - pos.getY();
                double hitZ = hit.getLocation().z - pos.getZ();

                BlockEntity be = level.getBlockEntity(pos);
                if (be != null && WireOverlayRenderer.isAimedAtConnector(
                        be, blockFacing, hitX, hitY, hitZ)) {
                    return InteractionResult.PASS;
                }
            }
        }

        if (!(level.getBlockEntity(pos) instanceof MonitorBlockEntity monBE)) {
            return InteractionResult.PASS;
        }

        // Валидация всех соединений монитора
        if (!level.isClientSide()) {
            monBE.validateAllConnections();
        }

        if (!monBE.isConnected()) {
            if (level.isClientSide()) {
                player.displayClientMessage(
                        Component.literal("§cNo computer connected!"), true);
            }
            return InteractionResult.FAIL;
        }

        BlockPos compPos = monBE.getConnectedPos();
        if (!(level.getBlockEntity(compPos) instanceof ComputerBlockEntity compBE)) {
            // Монитор думает что подключён, но блок не тот — разрываем
            if (!level.isClientSide()) monBE.disconnect();
            if (level.isClientSide()) {
                player.displayClientMessage(
                        Component.literal("§cComputer not found!"), true);
            }
            return InteractionResult.FAIL;
        }

        // Валидация компьютера
        if (!level.isClientSide()) {
            compBE.validateAllConnections();
        }

        if (!compBE.isPowered()) {
            if (level.isClientSide()) {
                player.displayClientMessage(
                        Component.literal("§cComputer is turned off!"), true);
            }
            return InteractionResult.FAIL;
        }

        // ЗАМОК: компьютером может пользоваться только один игрок за раз.
        // Проверку делаем на сервере (authoritative) и занимаем компьютер.
        if (!level.isClientSide()) {
            java.util.UUID holder = compBE.getActiveUser();
            // Если держатель оффлайн (вышел/крашнулся) — снимаем зависший замок
            if (holder != null && !holder.equals(player.getUUID())
                    && level.getServer() != null
                    && level.getServer().getPlayerList().getPlayer(holder) == null) {
                compBE.forceRelease();
            }

            if (!compBE.isFreeFor(player.getUUID())) {
                player.displayClientMessage(
                        Component.literal("§cКомпьютер уже используется другим игроком!"),
                        true);
                return InteractionResult.FAIL;
            }
            compBE.tryAcquire(player.getUUID());
        }

        // Открываем экран загрузки — передаём позицию компьютера.
        // Через DistExecutor, чтобы клиентские классы не грузились на сервере.
        // На клиенте дополнительно проверяем по синхронизированному состоянию,
        // чтобы не открыть GUI, если сервер откажет (занято).
        if (level.isClientSide()) {
            if (compBE.isInUse()
                    && !compBE.isFreeFor(player.getUUID())) {
                return InteractionResult.FAIL;
            }
            String username     = player.getName().getString();
            boolean hasKeyboard = monBE.getKeyboardPos() != null;
            boolean hasMouse    = monBE.getMousePos() != null;

            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    MTCClientHooks.openBootScreen(username, hasKeyboard, hasMouse, compPos)
            );
        }

        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
