// src/main/java/com/m1ght/mtc/client/renderers/WireRenderer.java

package com.m1ght.mtc.client.renderers;

import com.m1ght.mtc.common.blockentities.*;
import com.m1ght.mtc.common.items.WireItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@OnlyIn(Dist.CLIENT)
public class WireRenderer {

    private static final float WIRE_THICKNESS = 1.0f / 16.0f / 2.0f;
    private static final double SAG = 0.18;
    private static final int SEGMENTS = 16;

    private static final float R = 0.08f;
    private static final float G = 0.08f;
    private static final float B = 0.08f;
    private static final float A = 1.0f;

    @SubscribeEvent
    public void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS) return;

        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null || mc.player == null) return;

        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();

        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);

        VertexConsumer consumer = mc.renderBuffers().bufferSource()
                .getBuffer(MTCRenderTypes.WIRE);

        List<WireConnection> connections = collectConnections(level, mc.player.blockPosition());
        for (WireConnection conn : connections) {
            renderWire(poseStack, consumer, conn.from(), conn.to());
        }

        renderDraggingWire(poseStack, consumer, mc, level);

        mc.renderBuffers().bufferSource().endBatch(MTCRenderTypes.WIRE);
        poseStack.popPose();
    }

    // ============================================================
    // СОБИРАЕМ СОЕДИНЕНИЯ
    // ============================================================
    // src/main/java/com/m1ght/mtc/client/renderers/WireRenderer.java
// Меняем только collectConnections

    private List<WireConnection> collectConnections(Level level, BlockPos playerPos) {
        List<WireConnection> result = new ArrayList<>();
        Set<String> drawn = new HashSet<>();
        int renderDist = 16;
        int distSqr = renderDist * renderDist;

        // Идём по реестру загруженных блоков, а НЕ сканируем куб 33x33x33 каждый кадр
        for (ConnectableBlockEntity be :
                com.m1ght.mtc.client.ConnectableRegistry.all()) {
            BlockPos pos = be.getBlockPos();
            if (pos.distToCenterSqr(playerPos.getX() + 0.5,
                    playerPos.getY() + 0.5, playerPos.getZ() + 0.5) > distSqr) continue;

            BlockState state = level.getBlockState(pos);
            if (!state.hasProperty(HorizontalDirectionalBlock.FACING)) continue;
            Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);

            // Компьютер → Монитор
            if (be instanceof ComputerBlockEntity comp && comp.hasMonitor()) {
                BlockPos monPos = comp.getMonitorPos();
                BlockEntity monBE = level.getBlockEntity(monPos);

                // Проверяем что монитор существует И подключён к этому компьютеру
                if (!(monBE instanceof MonitorBlockEntity mon)) continue;
                if (!pos.equals(mon.getConnectedPos())) continue; // монитор не знает об этом компе

                String key = sortedKey(pos, monPos);
                if (!drawn.contains(key)) {
                    drawn.add(key);
                    Vec3 from = getComputerPortPos(pos, facing);
                    Vec3 to   = getMonitorComputerPortPos(level, monPos);
                    if (from != null && to != null) {
                        result.add(new WireConnection(from, to));
                    }
                }
            }

            // Монитор → Клавиатура
            if (be instanceof MonitorBlockEntity mon && mon.getKeyboardPos() != null) {
                BlockPos kbPos = mon.getKeyboardPos();
                BlockEntity kbBE = level.getBlockEntity(kbPos);

                // Проверяем что клавиатура существует И подключена к этому монитору
                if (!(kbBE instanceof KeyboardBlockEntity kb)) continue;
                if (!pos.equals(kb.getConnectedPos())) continue; // клава не знает об этом мониторе

                String key = sortedKey(pos, kbPos);
                if (!drawn.contains(key)) {
                    drawn.add(key);
                    Vec3 from = getMonitorPeripheralPortPos(level, pos);
                    Vec3 to   = getKeyboardPortPos(level, kbPos);
                    if (from != null && to != null) {
                        result.add(new WireConnection(from, to));
                    }
                }
            }

            // Монитор → Мышь
            if (be instanceof MonitorBlockEntity mon && mon.getMousePos() != null) {
                BlockPos mousePos = mon.getMousePos();
                BlockEntity mouseBE = level.getBlockEntity(mousePos);

                // Проверяем что мышь существует И подключена к этому монитору
                if (!(mouseBE instanceof MouseBlockEntity mouse)) continue;
                if (!pos.equals(mouse.getConnectedPos())) continue; // мышь не знает об этом мониторе

                String key = sortedKey(pos, mousePos);
                if (!drawn.contains(key)) {
                    drawn.add(key);
                    Vec3 from = getMonitorPeripheralPortPos(level, pos);
                    Vec3 to   = getMousePortPos(level, mousePos);
                    if (from != null && to != null) {
                        result.add(new WireConnection(from, to));
                    }
                }
            }
        }

        return result;
    }

    // ============================================================
    // ТЯНУЩИЙСЯ ПРОВОД — с учётом типа разъёма
    // ============================================================
    private void renderDraggingWire(PoseStack poseStack, VertexConsumer consumer,
                                    Minecraft mc, Level level) {
        if (mc.player == null) return;

        ItemStack held = mc.player.getMainHandItem();
        if (!(held.getItem() instanceof WireItem)) return;

        CompoundTag tag = held.getTag();
        if (tag == null || !tag.contains("FirstPos")) return;

        BlockPos firstPos = new BlockPos(
                tag.getInt("FirstX"),
                tag.getInt("FirstY"),
                tag.getInt("FirstZ")
        );

        // Тип разъёма который был выбран
        String connectorType = tag.contains("FirstConnector")
                ? tag.getString("FirstConnector")
                : "DEFAULT";

        BlockEntity be = level.getBlockEntity(firstPos);
        if (!(be instanceof ConnectableBlockEntity)) return;

        BlockState state = level.getBlockState(firstPos);
        if (!state.hasProperty(HorizontalDirectionalBlock.FACING)) return;
        Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);

        // Выбираем правильный порт
        Vec3 from = getPortPosForConnector(be, firstPos, facing, level, connectorType);
        if (from == null) return;

        Vec3 eyePos  = mc.player.getEyePosition();
        Vec3 lookVec = mc.player.getLookAngle();
        Vec3 rightVec = new Vec3(-lookVec.z, 0, lookVec.x).normalize();

        Vec3 to = eyePos
                .add(rightVec.scale(0.4))
                .add(0, -0.6, 0)
                .add(lookVec.scale(0.3));

        renderWire(poseStack, consumer, from, to);
    }

    // ============================================================
    // ВЫБОР ПОРТА ПО ТИПУ РАЗЪЁМА
    // ============================================================
    private Vec3 getPortPosForConnector(BlockEntity be, BlockPos pos,
                                        Direction facing, Level level,
                                        String connectorType) {
        if (be instanceof MonitorBlockEntity) {
            if ("MONITOR_PERIPHERAL".equals(connectorType)) {
                return getMonitorPeripheralPortPos(level, pos);
            } else {
                return getMonitorComputerPortPos(level, pos);
            }
        }
        return getPortPos(be, pos, facing, level);
    }

    // ============================================================
    // ПОЗИЦИИ ПОРТОВ
    // ============================================================
    private Vec3 getPortPos(BlockEntity be, BlockPos pos, Direction facing, Level level) {
        if (be instanceof ComputerBlockEntity)  return getComputerPortPos(pos, facing);
        if (be instanceof MonitorBlockEntity)   return getMonitorComputerPortPos(level, pos);
        if (be instanceof KeyboardBlockEntity)  return getKeyboardPortPos(level, pos);
        if (be instanceof MouseBlockEntity)     return getMousePortPos(level, pos);
        return null;
    }

    private Vec3 getComputerPortPos(BlockPos pos, Direction facing) {
        return getBackFacePoint(pos, facing,
                WireOverlayRenderer.COMPUTER_U,
                WireOverlayRenderer.COMPUTER_V);
    }

    private Vec3 getMonitorComputerPortPos(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.hasProperty(HorizontalDirectionalBlock.FACING)) return null;
        Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
        double u = WireOverlayRenderer.getLeftU(facing) + WireOverlayRenderer.MONITOR_SHIFT_RIGHT;
        return getBackFacePoint(pos, facing, u, WireOverlayRenderer.MONITOR_V);
    }

    private Vec3 getMonitorPeripheralPortPos(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.hasProperty(HorizontalDirectionalBlock.FACING)) return null;
        Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
        double u = WireOverlayRenderer.getRightU(facing) + WireOverlayRenderer.MONITOR_SHIFT_RIGHT;
        return getBackFacePoint(pos, facing, u, WireOverlayRenderer.MONITOR_V);
    }

    private Vec3 getKeyboardPortPos(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.hasProperty(HorizontalDirectionalBlock.FACING)) return null;
        Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
        double[] xz = WireOverlayRenderer.getPeripheralXZ(facing, WireOverlayRenderer.KEYBOARD_BACK_SHIFT);
        return new Vec3(pos.getX() + xz[0],
                pos.getY() + WireOverlayRenderer.PERIPHERAL_Y,
                pos.getZ() + xz[1]);
    }

    private Vec3 getMousePortPos(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.hasProperty(HorizontalDirectionalBlock.FACING)) return null;
        Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
        double[] xz = WireOverlayRenderer.getPeripheralXZ(facing, WireOverlayRenderer.MOUSE_BACK_SHIFT);
        return new Vec3(pos.getX() + xz[0],
                pos.getY() + WireOverlayRenderer.PERIPHERAL_Y,
                pos.getZ() + xz[1]);
    }

    private Vec3 getBackFacePoint(BlockPos pos, Direction facing, double u, double v) {
        double bx = pos.getX();
        double by = pos.getY();
        double bz = pos.getZ();
        Direction back = facing.getOpposite();
        return switch (back) {
            case NORTH -> new Vec3(bx + u, by + v, bz);
            case SOUTH -> new Vec3(bx + u, by + v, bz + 1.0);
            case WEST  -> new Vec3(bx,     by + v, bz + u);
            case EAST  -> new Vec3(bx + 1.0, by + v, bz + u);
            default    -> new Vec3(bx + u, by + v, bz);
        };
    }

    // ============================================================
    // РЕНДЕР ПРОВОДА
    // ============================================================
    private void renderWire(PoseStack poseStack, VertexConsumer consumer,
                            Vec3 from, Vec3 to) {
        Vec3[] points = buildCurve(from, to, SEGMENTS);
        Matrix4f matrix = poseStack.last().pose();
        for (int i = 0; i < points.length - 1; i++) {
            renderSegment(matrix, consumer, points[i], points[i + 1]);
        }
    }

    private Vec3[] buildCurve(Vec3 from, Vec3 to, int segments) {
        Vec3[] pts = new Vec3[segments + 1];
        double dist = Math.sqrt(
                (to.x - from.x) * (to.x - from.x) +
                        (to.z - from.z) * (to.z - from.z)
        );
        double sag = Math.min(SAG, dist * 0.25);
        for (int i = 0; i <= segments; i++) {
            double t = (double) i / segments;
            double x = from.x + (to.x - from.x) * t;
            double y = from.y + (to.y - from.y) * t;
            double z = from.z + (to.z - from.z) * t;
            double sagY = sag * 4.0 * t * (1.0 - t);
            y -= sagY;
            pts[i] = new Vec3(x, y, z);
        }
        return pts;
    }

    private void renderSegment(Matrix4f matrix, VertexConsumer consumer,
                               Vec3 a, Vec3 b) {
        float t = WIRE_THICKNESS;
        double dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
        double len = Math.sqrt(dx*dx + dy*dy + dz*dz);
        if (len < 1e-6) return;

        double nx = dx/len, ny = dy/len, nz = dz/len;
        double ux = 0, uy = 1, uz = 0;
        if (Math.abs(ny) > 0.99) { ux = 1; uy = 0; uz = 0; }

        double rx = uy*nz - uz*ny, ry = uz*nx - ux*nz, rz = ux*ny - uy*nx;
        double rLen = Math.sqrt(rx*rx + ry*ry + rz*rz);
        if (rLen < 1e-6) return;
        rx /= rLen; ry /= rLen; rz /= rLen;

        double upx = ny*rz - nz*ry, upy = nz*rx - nx*rz, upz = nx*ry - ny*rx;

        float[] ax = {
                (float)(a.x+rx*t+upx*t), (float)(a.x-rx*t+upx*t),
                (float)(a.x-rx*t-upx*t), (float)(a.x+rx*t-upx*t)
        };
        float[] ay = {
                (float)(a.y+ry*t+upy*t), (float)(a.y-ry*t+upy*t),
                (float)(a.y-ry*t-upy*t), (float)(a.y+ry*t-upy*t)
        };
        float[] az = {
                (float)(a.z+rz*t+upz*t), (float)(a.z-rz*t+upz*t),
                (float)(a.z-rz*t-upz*t), (float)(a.z+rz*t-upz*t)
        };
        float[] bx = {
                (float)(b.x+rx*t+upx*t), (float)(b.x-rx*t+upx*t),
                (float)(b.x-rx*t-upx*t), (float)(b.x+rx*t-upx*t)
        };
        float[] by = {
                (float)(b.y+ry*t+upy*t), (float)(b.y-ry*t+upy*t),
                (float)(b.y-ry*t-upy*t), (float)(b.y+ry*t-upy*t)
        };
        float[] bz = {
                (float)(b.z+rz*t+upz*t), (float)(b.z-rz*t+upz*t),
                (float)(b.z-rz*t-upz*t), (float)(b.z+rz*t-upz*t)
        };

        for (int i = 0; i < 4; i++) {
            int j = (i + 1) % 4;
            vertex(matrix, consumer, ax[i], ay[i], az[i]);
            vertex(matrix, consumer, ax[j], ay[j], az[j]);
            vertex(matrix, consumer, bx[j], by[j], bz[j]);
            vertex(matrix, consumer, bx[i], by[i], bz[i]);
        }
    }

    private void vertex(Matrix4f matrix, VertexConsumer consumer,
                        float x, float y, float z) {
        consumer.vertex(matrix, x, y, z).color(R, G, B, A).endVertex();
    }

    private String sortedKey(BlockPos a, BlockPos b) {
        String sa = a.getX() + "," + a.getY() + "," + a.getZ();
        String sb = b.getX() + "," + b.getY() + "," + b.getZ();
        return sa.compareTo(sb) < 0 ? sa + "-" + sb : sb + "-" + sa;
    }

    private record WireConnection(Vec3 from, Vec3 to) {}
}
