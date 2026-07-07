// src/main/java/com/m1ght/mtc/client/AabbEditor.java

package com.m1ght.mtc.client;

import com.m1ght.mtc.common.blocks.MonitorBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Внутриигровой редактор хитбокса (AABB) для отладки форм блоков.
 *
 * Координаты — в ПИКСЕЛЯХ МОДЕЛИ (как в Blockbench): 0..16 по X/Z и 0..~19 по Y.
 * Коробка рисуется поверх монитора, на который смотришь.
 *
 * Управление (когда смотришь на монитор):
 *   M  — вкл/выкл редактор
 *   ;  — выбрать следующую грань (minX, minY, minZ, maxX, maxY, maxZ)
 *   ,  — выбранная грань -1 пиксель
 *   .  — выбранная грань +1 пиксель
 *   P  — вывести текущие координаты в чат (и в лог)
 */
@OnlyIn(Dist.CLIENT)
public class AabbEditor {

    private static boolean enabled = false;

    // Редактируемая коробка в пикселях модели
    private static final float[] box = {0, 0, 0, 16, 19, 16}; // minX,minY,minZ,maxX,maxY,maxZ
    private static final String[] names = {"minX", "minY", "minZ", "maxX", "maxY", "maxZ"};
    private static int selected = 0;

    // ============================================================
    // КЛАВИШИ
    // ============================================================

    @SubscribeEvent
    public void onKey(InputEvent.Key event) {
        if (event.getAction() != GLFW.GLFW_PRESS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;

        switch (event.getKey()) {
            case GLFW.GLFW_KEY_M -> {
                enabled = !enabled;
                msg(mc, enabled
                        ? "§aРедактор AABB ВКЛ. ; — грань, , / . — +/-1px, P — вывести"
                        : "§eРедактор AABB ВЫКЛ");
            }
            case GLFW.GLFW_KEY_SEMICOLON -> {
                if (!enabled) return;
                selected = (selected + 1) % 6;
                msg(mc, "§bГрань: " + names[selected] + " = " + box[selected]);
            }
            case GLFW.GLFW_KEY_COMMA -> {
                if (!enabled) return;
                box[selected] -= 1;
                msg(mc, "§7" + names[selected] + " = " + box[selected]);
            }
            case GLFW.GLFW_KEY_PERIOD -> {
                if (!enabled) return;
                box[selected] += 1;
                msg(mc, "§7" + names[selected] + " = " + box[selected]);
            }
            case GLFW.GLFW_KEY_P -> {
                if (!enabled) return;
                String line = String.format(
                        "Block.box(%s, %s, %s, %s, %s, %s)",
                        fmt(box[0]), fmt(box[1]), fmt(box[2]),
                        fmt(box[3]), fmt(box[4]), fmt(box[5]));
                msg(mc, "§a" + line);
            }
        }
    }

    private static String fmt(float v) {
        return (v == Math.rint(v)) ? String.valueOf((int) v) : String.valueOf(v);
    }

    // ============================================================
    // РЕНДЕР КОРОБКИ В МИРЕ
    // ============================================================

    @SubscribeEvent
    public void onRenderLevel(RenderLevelStageEvent event) {
        if (!enabled) return;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        BlockPos lower = targetedMonitorLower(mc);
        if (lower == null) return;

        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buf =
                mc.renderBuffers().bufferSource();
        VertexConsumer vc = buf.getBuffer(RenderType.lines());

        // Координаты коробки в мире: пиксели/16 от нижнего блока
        double ox = lower.getX() - cam.x;
        double oy = lower.getY() - cam.y;
        double oz = lower.getZ() - cam.z;

        float x1 = box[0] / 16f, y1 = box[1] / 16f, z1 = box[2] / 16f;
        float x2 = box[3] / 16f, y2 = box[4] / 16f, z2 = box[5] / 16f;

        drawBox(pose, vc,
                ox + x1, oy + y1, oz + z1,
                ox + x2, oy + y2, oz + z2);

        buf.endBatch(RenderType.lines());
    }

    // Рисует ярко-зелёную коробку из 12 рёбер
    private void drawBox(PoseStack pose, VertexConsumer vc,
                         double x1, double y1, double z1,
                         double x2, double y2, double z2) {
        var m = pose.last().pose();
        var n = pose.last().normal();
        float r = 0.1F, g = 1.0F, b = 0.1F, a = 1.0F;

        // низ
        line(vc, m, n, x1, y1, z1, x2, y1, z1, r, g, b, a);
        line(vc, m, n, x2, y1, z1, x2, y1, z2, r, g, b, a);
        line(vc, m, n, x2, y1, z2, x1, y1, z2, r, g, b, a);
        line(vc, m, n, x1, y1, z2, x1, y1, z1, r, g, b, a);
        // верх
        line(vc, m, n, x1, y2, z1, x2, y2, z1, r, g, b, a);
        line(vc, m, n, x2, y2, z1, x2, y2, z2, r, g, b, a);
        line(vc, m, n, x2, y2, z2, x1, y2, z2, r, g, b, a);
        line(vc, m, n, x1, y2, z2, x1, y2, z1, r, g, b, a);
        // стойки
        line(vc, m, n, x1, y1, z1, x1, y2, z1, r, g, b, a);
        line(vc, m, n, x2, y1, z1, x2, y2, z1, r, g, b, a);
        line(vc, m, n, x2, y1, z2, x2, y2, z2, r, g, b, a);
        line(vc, m, n, x1, y1, z2, x1, y2, z2, r, g, b, a);
    }

    private void line(VertexConsumer vc, org.joml.Matrix4f m, org.joml.Matrix3f n,
                      double x1, double y1, double z1,
                      double x2, double y2, double z2,
                      float r, float g, float b, float a) {
        float dx = (float) (x2 - x1), dy = (float) (y2 - y1), dz = (float) (z2 - z1);
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-4F) return;
        dx /= len; dy /= len; dz /= len;
        vc.vertex(m, (float) x1, (float) y1, (float) z1)
                .color(r, g, b, a).normal(n, dx, dy, dz).endVertex();
        vc.vertex(m, (float) x2, (float) y2, (float) z2)
                .color(r, g, b, a).normal(n, dx, dy, dz).endVertex();
    }

    // ============================================================
    // OVERLAY С КООРДИНАТАМИ
    // ============================================================

    @SubscribeEvent
    public void onRenderGui(RenderGuiEvent.Post event) {
        if (!enabled) return;
        Minecraft mc = Minecraft.getInstance();
        GuiGraphics g = event.getGuiGraphics();

        int x = 6, y = 6;
        g.drawString(mc.font, "§a[Редактор AABB]  M-выкл  ;-грань  ,/.-±1  P-вывести",
                x, y, 0xFFFFFF, true);
        for (int i = 0; i < 6; i++) {
            String prefix = (i == selected) ? "§e> " : "§7  ";
            g.drawString(mc.font,
                    prefix + names[i] + " = " + fmt(box[i]),
                    x, y + 12 + i * 10, 0xFFFFFF, true);
        }
        g.drawString(mc.font,
                "§bBlock.box(" + fmt(box[0]) + ", " + fmt(box[1]) + ", " + fmt(box[2])
                        + ", " + fmt(box[3]) + ", " + fmt(box[4]) + ", " + fmt(box[5]) + ")",
                x, y + 12 + 6 * 10 + 4, 0xFFFFFF, true);
    }

    // ============================================================
    // ВСПОМОГАТЕЛЬНЫЕ
    // ============================================================

    // Возвращает позицию НИЖНЕЙ половины монитора, на который смотрит игрок
    private BlockPos targetedMonitorLower(Minecraft mc) {
        if (mc.level == null) return null;
        if (!(mc.hitResult instanceof BlockHitResult hit)) return null;
        if (mc.hitResult.getType() != HitResult.Type.BLOCK) return null;

        BlockPos pos = hit.getBlockPos();
        BlockState state = mc.level.getBlockState(pos);
        if (!(state.getBlock() instanceof MonitorBlock)) return null;

        if (state.getValue(MonitorBlock.HALF)
                == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER) {
            return pos.below();
        }
        return pos;
    }

    private void msg(Minecraft mc, String text) {
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.literal(text), true);
        }
    }
}
