// src/main/java/com/m1ght/mtc/client/gui/desktop/Taskbar.java

package com.m1ght.mtc.client.gui.desktop;

import com.m1ght.mtc.client.gui.MTCColors;
import com.m1ght.mtc.client.gui.MTCSizes;
import com.m1ght.mtc.client.gui.windows.BaseWindow;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public class Taskbar {

    // ============================================================
    // ТЕКСТУРЫ
    // ============================================================

    // TODO: заменить на текстуру когда будет готова
    // private static final ResourceLocation TASKBAR_BG =
    //     new ResourceLocation("mtc", "textures/gui/desktop/taskbar.png");

    // TODO: заменить на текстуру кнопки Пуск
    // private static final ResourceLocation START_BUTTON =
    //     new ResourceLocation("mtc", "textures/gui/desktop/start_button.png");

    // ============================================================
    // ФОРМАТТЕР ВРЕМЕНИ
    // ============================================================

    // Формат времени в часах — ЧЧ:ММ
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("HH:mm");

    // ============================================================
    // СОСТОЯНИЕ
    // ============================================================

    // Открыто ли меню Пуск
    private boolean startMenuOpen = false;

    // Ширина и высота экрана
    private final int screenW;
    private final int screenH;

    // Слушатель событий панели задач
    private final TaskbarListener listener;

    // ============================================================
    // ИНТЕРФЕЙС СЛУШАТЕЛЯ
    // ============================================================

    // Через этот интерфейс Taskbar сообщает DesktopScreen о действиях
    public interface TaskbarListener {
        void onStartMenuToggle();
        void onTaskbarWindowClick(BaseWindow window);
    }

    // ============================================================
    // КОНСТРУКТОР
    // ============================================================

    public Taskbar(int screenW, int screenH, TaskbarListener listener) {
        this.screenW  = screenW;
        this.screenH  = screenH;
        this.listener = listener;
    }

    // ============================================================
    // РЕНДЕР
    // ============================================================

    public void render(GuiGraphics graphics, Font font,
                       int mouseX, int mouseY,
                       List<BaseWindow> openWindows) {

        int taskbarY = screenH - MTCSizes.TASKBAR_HEIGHT;

        // Фон панели задач
        renderBackground(graphics, taskbarY);

        // Кнопка Пуск
        renderStartButton(graphics, font, taskbarY, mouseX, mouseY);

        // Разделитель после кнопки Пуск
        renderSeparator(graphics,
                MTCSizes.START_BUTTON_W + MTCSizes.START_BUTTON_MARGIN * 2 + 2,
                taskbarY);

        // Кнопки открытых окон
        renderWindowButtons(graphics, font, taskbarY, mouseX, mouseY, openWindows);

        // Часы справа
        renderClock(graphics, font, taskbarY, mouseX, mouseY);
    }

    // Фон панели задач в стиле Win95 (3D эффект)
    private void renderBackground(GuiGraphics graphics, int taskbarY) {
        // TODO: раскомментировать когда будет текстура:
        // graphics.blit(TASKBAR_BG, 0, taskbarY, 0, 0, screenW, MTCSizes.TASKBAR_HEIGHT, ...);

        // Основной фон
        graphics.fill(0, taskbarY, screenW, screenH, MTCColors.TASKBAR_BG);

        // Светлая грань сверху (3D эффект)
        graphics.fill(0, taskbarY, screenW, taskbarY + 1, MTCColors.BORDER_LIGHT);

        // Вторая светлая грань
        graphics.fill(0, taskbarY + 1, screenW, taskbarY + 2, MTCColors.BORDER_LIGHT);
    }

    // Кнопка Пуск
    private void renderStartButton(GuiGraphics graphics, Font font,
                                   int taskbarY, int mouseX, int mouseY) {
        int btnX = MTCSizes.START_BUTTON_MARGIN;
        int btnY = taskbarY + (MTCSizes.TASKBAR_HEIGHT - MTCSizes.START_BUTTON_H) / 2;

        boolean hovered = isOverStartButton(mouseX, mouseY, taskbarY);

        // TODO: раскомментировать когда будет текстура:
        // graphics.blit(START_BUTTON, btnX, btnY, ...);

        // Фон кнопки
        graphics.fill(btnX, btnY,
                btnX + MTCSizes.START_BUTTON_W,
                btnY + MTCSizes.START_BUTTON_H,
                startMenuOpen || hovered
                        ? MTCColors.BUTTON_PRESSED_BG
                        : MTCColors.BUTTON_BG);

        // 3D рамка кнопки
        render3DButton(graphics,
                btnX, btnY,
                MTCSizes.START_BUTTON_W,
                MTCSizes.START_BUTTON_H,
                startMenuOpen);

        // Текст "Пуск"
        String label = "Пуск";
        int textW = font.width(label);
        int textX = btnX + (MTCSizes.START_BUTTON_W - textW) / 2;
        int textY = btnY + (MTCSizes.START_BUTTON_H - 8) / 2;
        graphics.drawString(font, label, textX, textY, MTCColors.TEXT, false);
    }

    // Кнопки открытых окон
    private void renderWindowButtons(GuiGraphics graphics, Font font,
                                     int taskbarY, int mouseX, int mouseY,
                                     List<BaseWindow> openWindows) {
        // Начинаем после кнопки Пуск и разделителя
        int startX = MTCSizes.START_BUTTON_W
                + MTCSizes.START_BUTTON_MARGIN * 2
                + 6;

        int btnY = taskbarY + (MTCSizes.TASKBAR_HEIGHT - MTCSizes.START_BUTTON_H) / 2;

        for (int i = 0; i < openWindows.size(); i++) {
            BaseWindow window = openWindows.get(i);
            int btnX = startX + i * (MTCSizes.TASKBAR_APP_BTN_W + MTCSizes.TASKBAR_APP_BTN_GAP);

            // Не выходим за пределы панели задач (учитываем место для часов)
            if (btnX + MTCSizes.TASKBAR_APP_BTN_W > screenW - MTCSizes.CLOCK_W - 4) break;

            boolean hovered  = isOverWindowButton(mouseX, mouseY, btnX, btnY, taskbarY);
            boolean isActive = window.isFocused() && !window.isMinimized();

            // Фон кнопки
            graphics.fill(btnX, btnY,
                    btnX + MTCSizes.TASKBAR_APP_BTN_W,
                    btnY + MTCSizes.START_BUTTON_H,
                    isActive || hovered
                            ? MTCColors.BUTTON_PRESSED_BG
                            : MTCColors.BUTTON_BG);

            // 3D рамка
            render3DButton(graphics,
                    btnX, btnY,
                    MTCSizes.TASKBAR_APP_BTN_W,
                    MTCSizes.START_BUTTON_H,
                    isActive);

            // Текст — название окна, обрезаем если не влезает
            String title    = window.getTitle();
            int maxTextW    = MTCSizes.TASKBAR_APP_BTN_W - 8;
            while (font.width(title) > maxTextW && title.length() > 3) {
                title = title.substring(0, title.length() - 4) + "...";
            }

            graphics.drawString(font, title,
                    btnX + 4,
                    btnY + (MTCSizes.START_BUTTON_H - 8) / 2,
                    MTCColors.TEXT, false);
        }
    }

    // Разделитель — вертикальная черта
    private void renderSeparator(GuiGraphics graphics, int sepX, int taskbarY) {
        graphics.fill(sepX, taskbarY + 3,
                sepX + 1, taskbarY + MTCSizes.TASKBAR_HEIGHT - 3,
                MTCColors.BORDER_DARK);
        graphics.fill(sepX + 1, taskbarY + 3,
                sepX + 2, taskbarY + MTCSizes.TASKBAR_HEIGHT - 3,
                MTCColors.BORDER_LIGHT);
    }

    // Часы в правом углу
    private void renderClock(GuiGraphics graphics, Font font,
                             int taskbarY, int mouseX, int mouseY) {
        String time = LocalTime.now().format(TIME_FORMAT);
        int timeW   = font.width(time);

        int clockX = screenW - MTCSizes.CLOCK_W;
        int clockY = taskbarY;

        // Разделитель перед часами
        renderSeparator(graphics, clockX - 4, taskbarY);

        // Фон секции часов (углублённый — инвертированный 3D)
        graphics.fill(clockX, clockY + 2,
                clockX + MTCSizes.CLOCK_W - 2,
                clockY + MTCSizes.TASKBAR_HEIGHT - 2,
                MTCColors.BUTTON_BG);

        // Рамка (инвертированная — углублённая)
        graphics.fill(clockX, clockY + 2,
                clockX + MTCSizes.CLOCK_W - 2, clockY + 3,
                MTCColors.BORDER_DARK);
        graphics.fill(clockX, clockY + 2,
                clockX + 1, clockY + MTCSizes.TASKBAR_HEIGHT - 2,
                MTCColors.BORDER_DARK);
        graphics.fill(clockX, clockY + MTCSizes.TASKBAR_HEIGHT - 3,
                clockX + MTCSizes.CLOCK_W - 2, clockY + MTCSizes.TASKBAR_HEIGHT - 2,
                MTCColors.BORDER_LIGHT);
        graphics.fill(clockX + MTCSizes.CLOCK_W - 3, clockY + 2,
                clockX + MTCSizes.CLOCK_W - 2, clockY + MTCSizes.TASKBAR_HEIGHT - 2,
                MTCColors.BORDER_LIGHT);

        // Текст времени по центру секции
        graphics.drawString(font, time,
                clockX + (MTCSizes.CLOCK_W - timeW) / 2,
                clockY + (MTCSizes.TASKBAR_HEIGHT - 8) / 2,
                MTCColors.TEXT, false);
    }

    // 3D рамка кнопки в стиле Win95
    private void render3DButton(GuiGraphics graphics,
                                int bx, int by, int bw, int bh,
                                boolean pressed) {
        if (pressed) {
            // Нажатая кнопка — тёмная сверху/слева
            graphics.fill(bx, by, bx + bw, by + 1, MTCColors.BORDER_DARKEST);
            graphics.fill(bx, by, bx + 1, by + bh, MTCColors.BORDER_DARKEST);
            graphics.fill(bx + 1, by + 1, bx + bw - 1, by + 2, MTCColors.BORDER_DARK);
            graphics.fill(bx + 1, by + 1, bx + 2, by + bh - 1, MTCColors.BORDER_DARK);
        } else {
            // Обычная кнопка — светлая сверху/слева
            graphics.fill(bx, by, bx + bw, by + 1, MTCColors.BORDER_LIGHT);
            graphics.fill(bx, by, bx + 1, by + bh, MTCColors.BORDER_LIGHT);
            graphics.fill(bx, by + bh - 1, bx + bw, by + bh, MTCColors.BORDER_DARKEST);
            graphics.fill(bx + bw - 1, by, bx + bw, by + bh, MTCColors.BORDER_DARKEST);
            graphics.fill(bx + 1, by + bh - 2, bx + bw - 1, by + bh - 1, MTCColors.BORDER_DARK);
            graphics.fill(bx + bw - 2, by + 1, bx + bw - 1, by + bh - 1, MTCColors.BORDER_DARK);
        }
    }

    // ============================================================
    // ОБРАБОТКА КЛИКОВ
    // ============================================================

    public boolean mouseClicked(double mouseX, double mouseY, int button,
                                List<BaseWindow> openWindows) {
        int mx = (int) mouseX;
        int my = (int) mouseY;
        int taskbarY = screenH - MTCSizes.TASKBAR_HEIGHT;

        // Клик не на панели задач
        if (my < taskbarY) return false;

        // Клик на кнопку Пуск
        if (isOverStartButton(mx, my, taskbarY)) {
            startMenuOpen = !startMenuOpen;
            listener.onStartMenuToggle();
            return true;
        }

        // Клик на кнопку окна
        int startX = MTCSizes.START_BUTTON_W
                + MTCSizes.START_BUTTON_MARGIN * 2
                + 6;
        int btnY = taskbarY + (MTCSizes.TASKBAR_HEIGHT - MTCSizes.START_BUTTON_H) / 2;

        for (int i = 0; i < openWindows.size(); i++) {
            int btnX = startX + i * (MTCSizes.TASKBAR_APP_BTN_W + MTCSizes.TASKBAR_APP_BTN_GAP);
            if (isOverWindowButton(mx, my, btnX, btnY, taskbarY)) {
                listener.onTaskbarWindowClick(openWindows.get(i));
                return true;
            }
        }

        return true; // Клик на панели задач но не на кнопке — всё равно поглощаем
    }

    // ============================================================
    // ПРОВЕРКИ ПОПАДАНИЯ КУРСОРА
    // ============================================================

    private boolean isOverStartButton(int mx, int my, int taskbarY) {
        int btnY = taskbarY + (MTCSizes.TASKBAR_HEIGHT - MTCSizes.START_BUTTON_H) / 2;
        return mx >= MTCSizes.START_BUTTON_MARGIN
                && mx <= MTCSizes.START_BUTTON_MARGIN + MTCSizes.START_BUTTON_W
                && my >= btnY
                && my <= btnY + MTCSizes.START_BUTTON_H;
    }

    private boolean isOverWindowButton(int mx, int my,
                                       int btnX, int btnY, int taskbarY) {
        return mx >= btnX
                && mx <= btnX + MTCSizes.TASKBAR_APP_BTN_W
                && my >= btnY
                && my <= btnY + MTCSizes.START_BUTTON_H;
    }

    // ============================================================
    // ГЕТТЕРЫ И СЕТТЕРЫ
    // ============================================================

    public boolean isStartMenuOpen()  { return startMenuOpen; }

    public void closeStartMenu()      { startMenuOpen = false; }

    public void toggleStartMenu()     { startMenuOpen = !startMenuOpen; }
}