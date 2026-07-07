// src/main/java/com/m1ght/mtc/client/GuiScaleManager.java

package com.m1ght.mtc.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Принудительный масштаб GUI для экранов компьютера.
 *
 * Чтобы рабочий стол выглядел одинаково при любом масштабе GUI игрока, при
 * открытии компьютера принудительно выставляем фиксированный масштаб, а при
 * выходе возвращаем исходный.
 *
 * Так раскладка (иконки, окна) не зависит от настроек игрока — критично и для
 * мультиплеера, где у всех разный масштаб.
 */
@OnlyIn(Dist.CLIENT)
public final class GuiScaleManager {

    private GuiScaleManager() {}

    // Фиксированный масштаб экранов компьютера
    public static final int FORCED_SCALE = 3;

    // Сохранённый масштаб игрока (null = сейчас не форсим)
    private static Integer savedScale = null;

    // Раньше форсили масштаб GUI ×3, чтобы раскладка не плыла. Теперь рабочий стол
    // живёт в фиксированном ВИРТУАЛЬНОМ разрешении и масштабируется под окно сам,
    // поэтому менять масштаб игроку больше не нужно — методы оставлены пустыми,
    // чтобы не трогать места вызова.
    public static void force() {
        // no-op
    }

    public static void restore() {
        // no-op
    }

    // Сейчас активен принудительный масштаб?
    public static boolean isForced() {
        return savedScale != null;
    }
}
