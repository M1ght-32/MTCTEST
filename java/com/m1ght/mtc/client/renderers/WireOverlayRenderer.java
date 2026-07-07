// src/main/java/com/m1ght/mtc/client/renderers/WireOverlayRenderer.java

package com.m1ght.mtc.client.renderers;

import com.m1ght.mtc.common.blockentities.*;
import com.m1ght.mtc.common.items.WireItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

@OnlyIn(Dist.CLIENT)
public class WireOverlayRenderer {

    // ===== Константы — public чтобы WireRenderer мог использовать =====
    public static final double SIZE   = 0.08;
    public static final double DEPTH  = 0.06;
    public static final double OFFSET = 0.002;

    public static final double COMPUTER_U = 0.65;
    public static final double COMPUTER_V = 0.50;

    public static final double MONITOR_V           = 0.46;
    public static final double MONITOR_SHIFT_RIGHT = 0.0;

    public static final double PERIPHERAL_Y        = 0.125;
    public static final double MOUSE_BACK_SHIFT    = 0.16;
    public static final double KEYBOARD_BACK_SHIFT = 0.23;
    public static final double MOUSE_SIZE          = 0.06;
    public static final double KEYBOARD_SIZE       = 0.055;

    private static final int SEARCH_RADIUS = 8;

    @SubscribeEvent
    public void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS) return;

        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null) return;

        ItemStack held = player.getMainHandItem();
        if (!(held.getItem() instanceof WireItem)) return;

        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        BlockPos playerPos = player.blockPosition();

        HitResult hitResult = mc.hitResult;
        BlockPos aimPos = null;
        double aimX = 0, aimY = 0, aimZ = 0;

        if (hitResult != null && hitResult.getType() == HitResult.Type.BLOCK) {
            BlockHitResult blockHit = (BlockHitResult) hitResult;
            aimPos = blockHit.getBlockPos();
            aimX = blockHit.getLocation().x - aimPos.getX();
            aimY = blockHit.getLocation().y - aimPos.getY();
            aimZ = blockHit.getLocation().z - aimPos.getZ();
        }

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.lines());

        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);

        int distSqr = SEARCH_RADIUS * SEARCH_RADIUS;
        // Идём по реестру загруженных блоков, без сканирования куба каждый кадр
        for (ConnectableBlockEntity be :
                com.m1ght.mtc.client.ConnectableRegistry.all()) {
            BlockPos immutablePos = be.getBlockPos();
            if (immutablePos.distToCenterSqr(playerPos.getX() + 0.5,
                    playerPos.getY() + 0.5, playerPos.getZ() + 0.5) > distSqr) continue;

            BlockState state = mc.level.getBlockState(immutablePos);
            if (!state.hasProperty(HorizontalDirectionalBlock.FACING)) continue;

            Direction blockFacing = state.getValue(HorizontalDirectionalBlock.FACING);
            ConnectorInfo[] connectors = getConnectors(be, blockFacing);
            if (connectors == null) continue;

            poseStack.pushPose();
            poseStack.translate(immutablePos.getX(), immutablePos.getY(), immutablePos.getZ());

            for (ConnectorInfo connector : connectors) {
                AABB box = getConnectorAABB(connector, blockFacing);

                boolean isAimed = false;
                if (immutablePos.equals(aimPos)) {
                    isAimed = box.inflate(0.02).contains(aimX, aimY, aimZ);
                }

                float r = isAimed ? 1.0f : 0.6f;
                float g = isAimed ? 1.0f : 0.6f;
                float b = 0.0f;
                float a = isAimed ? 1.0f : 0.4f;

                LevelRenderer.renderLineBox(poseStack, consumer, box, r, g, b, a);
            }

            poseStack.popPose();
        }

        poseStack.popPose();
        bufferSource.endBatch(RenderType.lines());
    }

    // ============================================================
    // СТАТИЧЕСКИЕ ПУБЛИЧНЫЕ МЕТОДЫ
    // ============================================================

    public static boolean isAimedAtConnector(BlockEntity be, Direction blockFacing,
                                             double hitX, double hitY, double hitZ) {
        ConnectorInfo[] connectors = getConnectors(be, blockFacing);
        if (connectors == null) return false;

        for (ConnectorInfo connector : connectors) {
            AABB box = getConnectorAABB(connector, blockFacing);
            if (box.inflate(0.03).contains(hitX, hitY, hitZ)) {
                return true;
            }
        }
        return false;
    }

    // PUBLIC — используется в WireItem
    public static ConnectorInfo[] getConnectors(BlockEntity be, Direction facing) {
        if (be instanceof ComputerBlockEntity) {
            return new ConnectorInfo[]{
                    new ConnectorInfo(COMPUTER_U, COMPUTER_V, ConnectorType.COMPUTER)
            };
        }
        if (be instanceof MonitorBlockEntity) {
            return new ConnectorInfo[]{
                    new ConnectorInfo(getLeftU(facing),  MONITOR_V, ConnectorType.MONITOR_COMPUTER),
                    new ConnectorInfo(getRightU(facing), MONITOR_V, ConnectorType.MONITOR_PERIPHERAL)
            };
        }
        if (be instanceof KeyboardBlockEntity) {
            double[] xz = getPeripheralXZ(facing, KEYBOARD_BACK_SHIFT);
            return new ConnectorInfo[]{
                    new ConnectorInfo(xz[0], xz[1], ConnectorType.KEYBOARD)
            };
        }
        if (be instanceof MouseBlockEntity) {
            double[] xz = getPeripheralXZ(facing, MOUSE_BACK_SHIFT);
            return new ConnectorInfo[]{
                    new ConnectorInfo(xz[0], xz[1], ConnectorType.MOUSE)
            };
        }
        return null;
    }

    // PUBLIC — используется в WireItem и WireRenderer
    public static AABB getConnectorAABB(ConnectorInfo connector, Direction facing) {
        if (connector.type == ConnectorType.KEYBOARD
                || connector.type == ConnectorType.MOUSE) {
            double x = connector.u;
            double z = connector.v;
            double size = (connector.type == ConnectorType.KEYBOARD)
                    ? KEYBOARD_SIZE : MOUSE_SIZE;
            return new AABB(
                    x - size, PERIPHERAL_Y - size, z - size,
                    x + size, PERIPHERAL_Y + size, z + size
            );
        }

        double u = connector.u;
        double v = connector.v;
        Direction backFace = facing.getOpposite();

        return switch (backFace) {
            case NORTH -> new AABB(u-SIZE, v-SIZE, -OFFSET-DEPTH,  u+SIZE, v+SIZE, -OFFSET);
            case SOUTH -> new AABB(u-SIZE, v-SIZE,  1.0+OFFSET,    u+SIZE, v+SIZE,  1.0+OFFSET+DEPTH);
            case WEST  -> new AABB(-OFFSET-DEPTH, v-SIZE, u-SIZE, -OFFSET,        v+SIZE, u+SIZE);
            case EAST  -> new AABB( 1.0+OFFSET,   v-SIZE, u-SIZE,  1.0+OFFSET+DEPTH, v+SIZE, u+SIZE);
            default    -> new AABB(u-SIZE, v-SIZE, -OFFSET-DEPTH,  u+SIZE, v+SIZE, -OFFSET);
        };
    }

    public static double getLeftU(Direction facing) {
        return switch (facing) {
            case NORTH, WEST -> 0.35;
            default          -> 0.65;
        };
    }

    public static double getRightU(Direction facing) {
        return switch (facing) {
            case NORTH, WEST -> 0.65;
            default          -> 0.35;
        };
    }

    public static double[] getPeripheralXZ(Direction facing, double backShift) {
        double x = 0.5, z = 0.5;
        Direction back = facing.getOpposite();
        switch (back) {
            case NORTH -> z -= backShift;
            case SOUTH -> z += backShift;
            case WEST  -> x -= backShift;
            case EAST  -> x += backShift;
        }
        return new double[]{x, z};
    }

    // ============================================================
    // PUBLIC классы — доступны из WireItem
    // ============================================================

    public static class ConnectorInfo {
        public final double u;
        public final double v;
        public final ConnectorType type;

        public ConnectorInfo(double u, double v, ConnectorType type) {
            this.u = u;
            this.v = v;
            this.type = type;
        }
    }

    public enum ConnectorType {
        COMPUTER,
        MONITOR_COMPUTER,
        MONITOR_PERIPHERAL,
        KEYBOARD,
        MOUSE
    }
}
