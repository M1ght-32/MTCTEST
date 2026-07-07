// src/main/java/com/m1ght/mtc/client/renderers/MonitorRenderer.java

package com.m1ght.mtc.client.renderers;

import com.m1ght.mtc.common.blockentities.ComputerBlockEntity;
import com.m1ght.mtc.common.blockentities.MonitorBlockEntity;
import com.m1ght.mtc.common.blocks.MonitorBlock;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Matrix4f;

/**
 * Рендерит «живой» экран компьютера на грань монитора.
 *
 * Берёт offscreen-текстуру из ScreenTextureManager (туда каждый кадр рисуется
 * рабочий стол) и натягивает её на стеклянную часть модели монитора.
 *
 * ВНИМАНИЕ: координаты грани экрана подобраны примерно по модели и почти точно
 * потребуют подгонки по скриншотам.
 */
public class MonitorRenderer implements BlockEntityRenderer<MonitorBlockEntity> {

    // Область экрана на модели (в пикселях): стекло [1,6,1]→[15,18,1], перёд z=1.
    // Подгоняется по скринам.
    private static final float SCREEN_X1 = 1f / 16f;
    private static final float SCREEN_X2 = 15f / 16f;
    private static final float SCREEN_Y1 = 6f / 16f;
    private static final float SCREEN_Y2 = 18f / 16f;
    private static final float SCREEN_Z  = 0.95f / 16f; // чуть перед стеклом

    public MonitorRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(MonitorBlockEntity be, float partialTick, PoseStack pose,
                       net.minecraft.client.renderer.MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        if (be.getLevel() == null) return;

        // Монитор должен быть подключён к включённому компьютеру
        if (!be.isConnected()) return;
        BlockPos compPos = be.getConnectedPos();
        if (!(be.getLevel().getBlockEntity(compPos) instanceof ComputerBlockEntity comp))
            return;
        if (!comp.isPowered()) return;

        // Текстура экрана этого компьютера
        int texId = ScreenTextureManager.getTexture(compPos);
        if (texId < 0) return;

        // Направление монитора
        Direction facing = be.getBlockState().getValue(HorizontalDirectionalBlock.FACING);

        pose.pushPose();
        // Поворачиваем как blockstate-модель. Axis.YP вращает ПРОТИВ часовой
        // (вид сверху), а blockstate "y" — ПО часовой, поэтому для east/west
        // значения зеркальны (это и был баг с рендером на задней грани).
        float rot = switch (facing) {
            case SOUTH -> 180f;
            case WEST  -> 90f;
            case EAST  -> 270f;
            default    -> 0f;   // NORTH
        };
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(rot));
        pose.translate(-0.5, -0.5, -0.5);

        Matrix4f mat = pose.last().pose();

        // Рисуем текстурированный квад на передней грани (север модели, z≈0)
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, texId);
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull(); // экран виден с обеих сторон, без отсечения
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);

        Tesselator tess = Tesselator.getInstance();
        BufferBuilder bb = tess.getBuilder();
        bb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);

        // UV: флип по V (буфер снизу-вверх) и флип по U (иначе текст зеркальный).
        // Левым вершинам даём u=1, правым u=0.
        bb.vertex(mat, SCREEN_X1, SCREEN_Y2, SCREEN_Z).uv(1f, 1f).endVertex(); // верх-лево
        bb.vertex(mat, SCREEN_X1, SCREEN_Y1, SCREEN_Z).uv(1f, 0f).endVertex(); // низ-лево
        bb.vertex(mat, SCREEN_X2, SCREEN_Y1, SCREEN_Z).uv(0f, 0f).endVertex(); // низ-право
        bb.vertex(mat, SCREEN_X2, SCREEN_Y2, SCREEN_Z).uv(0f, 1f).endVertex(); // верх-право

        tess.end();

        RenderSystem.enableCull();
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        pose.popPose();
    }

    // Рендерим даже если игрок далеко смотрит мимо блока соседнего чанка
    @Override
    public boolean shouldRenderOffScreen(MonitorBlockEntity be) {
        return false;
    }

    @Override
    public int getViewDistance() {
        return 64;
    }
}
