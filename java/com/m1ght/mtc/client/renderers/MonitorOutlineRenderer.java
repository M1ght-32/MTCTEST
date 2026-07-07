// src/main/java/com/m1ght/mtc/client/renderers/MonitorOutlineRenderer.java

package com.m1ght.mtc.client.renderers;

import com.m1ght.mtc.common.blocks.MonitorBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Кастомный контур выделения монитора.
 *
 * Монитор — структура из 2 блоков. Чтобы при наведении он выглядел как ОДИН
 * цельный объект, перехватываем стандартную отрисовку контура и рисуем
 * объединённый контур обеих половин (нижняя + верхняя со сдвигом).
 */
@OnlyIn(Dist.CLIENT)
public class MonitorOutlineRenderer {

    @SubscribeEvent
    public void onRenderHighlight(RenderHighlightEvent.Block event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;

        BlockPos hitPos = event.getTarget().getBlockPos();
        BlockState state = mc.level.getBlockState(hitPos);
        if (!(state.getBlock() instanceof MonitorBlock)) return;

        // Определяем позицию НИЖНЕЙ половины (точка отсчёта структуры)
        BlockPos lowerPos = state.getValue(MonitorBlock.HALF) == DoubleBlockHalf.UPPER
                ? hitPos.below() : hitPos;
        BlockState lowerState = mc.level.getBlockState(lowerPos);
        if (!(lowerState.getBlock() instanceof MonitorBlock)) return;

        BlockPos upperPos = lowerPos.above();
        BlockState upperState = mc.level.getBlockState(upperPos);

        // Отменяем стандартный контур — рисуем свой объединённый
        event.setCanceled(true);

        PoseStack pose = event.getPoseStack();
        Vec3 cam = event.getCamera().getPosition();
        VertexConsumer vc = event.getMultiBufferSource()
                .getBuffer(RenderType.lines());

        // Объединяем формы обеих половин в ОДНУ (верхнюю сдвигаем на 1 блок вверх).
        // Shapes.or убирает совпадающую внутреннюю грань — шва между блоками не будет.
        VoxelShape combined = lowerState.getShape(mc.level, lowerPos);
        if (upperState.getBlock() instanceof MonitorBlock) {
            VoxelShape upper = upperState.getShape(mc.level, upperPos)
                    .move(0.0, 1.0, 0.0);
            combined = Shapes.or(combined, upper);
        }

        // Рисуем единый контур относительно нижней половины
        drawShape(pose, vc, combined, lowerPos, cam);
    }

    // Рисует рёбра VoxelShape в мировых координатах с учётом позиции камеры
    private void drawShape(PoseStack pose, VertexConsumer vc, VoxelShape shape,
                           BlockPos pos, Vec3 cam) {
        double dx = pos.getX() - cam.x;
        double dy = pos.getY() - cam.y;
        double dz = pos.getZ() - cam.z;

        var matrix = pose.last().pose();
        var normal = pose.last().normal();

        // Рисуем все рёбра формы как линии (метод LevelRenderer.renderShape приватный)
        shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> {
            float nx = (float) (x2 - x1);
            float ny = (float) (y2 - y1);
            float nz = (float) (z2 - z1);
            float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (len < 1.0E-4F) return;
            nx /= len; ny /= len; nz /= len;

            vc.vertex(matrix, (float) (x1 + dx), (float) (y1 + dy), (float) (z1 + dz))
                    .color(0.0F, 0.0F, 0.0F, 0.4F)
                    .normal(normal, nx, ny, nz)
                    .endVertex();
            vc.vertex(matrix, (float) (x2 + dx), (float) (y2 + dy), (float) (z2 + dz))
                    .color(0.0F, 0.0F, 0.0F, 0.4F)
                    .normal(normal, nx, ny, nz)
                    .endVertex();
        });
    }
}
