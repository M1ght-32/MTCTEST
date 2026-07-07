// src/main/java/com/m1ght/mtc/client/renderers/ScreenTextureManager.java

package com.m1ght.mtc.client.renderers;

import com.m1ght.mtc.client.GuiScaleManager;
import com.m1ght.mtc.client.gui.screens.DesktopScreen;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/**
 * Управляет offscreen-текстурами экранов компьютеров.
 *
 * Для каждого активного ПК хранит RenderTarget (фреймбуфер) и каждый кадр
 * рендерит туда его DesktopScreen. Эту текстуру затем натягивает на грань
 * монитора BlockEntityRenderer — так экран «живёт» в реальном времени.
 */
@OnlyIn(Dist.CLIENT)
public final class ScreenTextureManager {

    private ScreenTextureManager() {}

    // Фиксированное виртуальное разрешение экрана компьютера (логические пиксели).
    // Всё рисуется в этот размер независимо от окна/масштаба Майна.
    public static final int VIRTUAL_W = 480;
    public static final int VIRTUAL_H = 360;

    // Фреймбуфер на каждый компьютер
    private static final Map<BlockPos, RenderTarget> targets = new HashMap<>();

    // Возвращает GL id цветовой текстуры экрана (или -1, если нет)
    public static int getTexture(BlockPos computerPos) {
        RenderTarget t = targets.get(computerPos);
        return t != null ? t.getColorTextureId() : -1;
    }

    public static boolean has(BlockPos computerPos) {
        return targets.containsKey(computerPos);
    }

    // Создаёт/пересоздаёт фреймбуфер нужного размера
    private static RenderTarget getOrCreate(BlockPos computerPos, int w, int h) {
        RenderTarget t = targets.get(computerPos);
        if (t == null || t.width != w || t.height != h) {
            if (t != null) t.destroyBuffers();
            t = new TextureTarget(w, h, true, Minecraft.ON_OSX);
            t.setClearColor(0f, 0f, 0f, 1f);
            targets.put(computerPos, t);
        }
        return t;
    }

    /**
     * Рендерит экран компьютера в его фреймбуфер.
     * Размер буфера = текущее gui-разрешение, чтобы раскладка совпадала с тем,
     * что игрок видит при открытии на весь экран (иначе окна обрезаются).
     */
    public static void renderToTexture(BlockPos computerPos, DesktopScreen screen,
                                       float partialTick) {
        Minecraft mc = Minecraft.getInstance();

        // Размер текстуры = размер самого экрана. Наблюдательные экраны живут в
        // фиксированном виртуальном разрешении (одинаковая картинка у всех на блоке);
        // свой открытый экран рендерится в своём (реальном) размере.
        int w = screen.width  > 0 ? screen.width  : VIRTUAL_W;
        int h = screen.height > 0 ? screen.height : VIRTUAL_H;

        RenderTarget target = getOrCreate(computerPos, w, h);

        // Сохраняем текущую проекцию и сортировку
        Matrix4f savedProj = RenderSystem.getProjectionMatrix();
        VertexSorting savedSort = RenderSystem.getVertexSorting();

        // Включаем наш фреймбуфер и очищаем
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);

        // Ортографическая проекция как у ванильного GUI
        Matrix4f ortho = new Matrix4f().setOrtho(
                0.0F, w, h, 0.0F, 1000.0F, 21000.0F);
        RenderSystem.setProjectionMatrix(ortho, VertexSorting.ORTHOGRAPHIC_Z);

        PoseStack modelView = RenderSystem.getModelViewStack();
        modelView.pushPose();
        modelView.setIdentity();
        modelView.translate(0.0, 0.0, -11000.0);
        RenderSystem.applyModelViewMatrix();

        // Рисуем экран
        GuiGraphics gg = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
        try {
            screen.render(gg, -1, -1, partialTick);
            gg.flush();
        } catch (Exception ignored) {
            // Любая ошибка рендера экрана не должна валить рендер мира
        }

        modelView.popPose();
        RenderSystem.applyModelViewMatrix();

        // Возвращаем основной фреймбуфер и проекцию
        mc.getMainRenderTarget().bindWrite(true);
        RenderSystem.setProjectionMatrix(savedProj, savedSort);
    }

    // Удалить фреймбуфер одного ПК
    public static void remove(BlockPos computerPos) {
        RenderTarget t = targets.remove(computerPos);
        if (t != null) t.destroyBuffers();
    }

    // Очистить всё (при выходе из мира)
    public static void clearAll() {
        for (RenderTarget t : targets.values()) {
            t.destroyBuffers();
        }
        targets.clear();
    }
}
