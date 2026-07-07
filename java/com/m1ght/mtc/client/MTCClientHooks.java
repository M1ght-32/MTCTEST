// src/main/java/com/m1ght/mtc/client/MTCClientHooks.java

package com.m1ght.mtc.client;

import com.m1ght.mtc.client.gui.screens.BootScreen;
import com.m1ght.mtc.client.gui.screens.DesktopScreen;
import com.m1ght.mtc.common.blockentities.ComputerBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Клиентские хуки MTC.
 *
 * Вынесены в отдельный класс, чтобы common-код (блоки) не ссылался напрямую
 * на клиентские классы (Minecraft, экраны). Вызывать только через
 * DistExecutor — иначе на выделённом сервере класс не должен загружаться.
 */
@OnlyIn(Dist.CLIENT)
public class MTCClientHooks {

    // Открывает компьютер на клиенте.
    // Порядок: активная сессия → сохранённое состояние (минуя boot/login) → загрузка.
    public static void openBootScreen(String username, boolean hasKeyboard,
                                      boolean hasMouse, BlockPos computerPos) {
        // Принудительный фиксированный масштаб GUI — чтобы рабочий стол выглядел
        // одинаково при любых настройках игрока (важно для мультиплеера).
        GuiScaleManager.force();

        // 1. Уже открытая сессия в этом заходе
        if (DesktopSessionCache.has(computerPos)) {
            Minecraft.getInstance().setScreen(
                    DesktopSessionCache.get(computerPos));
            return;
        }

        // 2. Есть сохранённое состояние рабочего стола (после рестарта/перезахода) —
        //    открываем рабочий стол сразу, без boot/login
        if (hasSavedDesktop(computerPos)) {
            Minecraft.getInstance().setScreen(
                    new DesktopScreen(username, hasKeyboard, hasMouse, computerPos));
            return;
        }

        // 3. Первый запуск — экран загрузки
        Minecraft.getInstance().setScreen(
                new BootScreen(username, hasKeyboard, hasMouse, computerPos)
        );
    }

    // Проверяет, есть ли у компьютера сохранённое состояние рабочего стола
    private static boolean hasSavedDesktop(BlockPos computerPos) {
        if (Minecraft.getInstance().level == null) return false;
        var be = Minecraft.getInstance().level.getBlockEntity(computerPos);
        if (be instanceof ComputerBlockEntity comp) {
            return comp.getDesktopState() != null
                    && comp.getDesktopState().contains("Windows");
        }
        return false;
    }
}
