// src/main/java/com/m1ght/mtc/client/gui/windows/SaveAsDialog.java

package com.m1ght.mtc.client.gui.windows;

import com.m1ght.mtc.client.gui.MTCColors;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class SaveAsDialog extends BaseWindow {

    // ============================================================
    // КОНСТАНТЫ
    // ============================================================

    // Размеры диалога
    private static final int DIALOG_W       = 260;
    private static final int DIALOG_H       = 110;

    // Размеры поля ввода
    private static final int FIELD_H        = 18;
    private static final int PADDING        = 12;

    // Цвета
    private static final int COLOR_BG       = 0xFFC0C0C0; // серый фон Win95
    private static final int COLOR_ERROR    = 0xFFFF0000; // красный текст ошибки
    private static final int COLOR_FIELD_BG = 0xFFFFFFFF; // белый фон поля
    private static final int COLOR_TEXT     = 0xFF000000; // чёрный текст

    // ============================================================
    // СОСТОЯНИЕ
    // ============================================================

    // Введённое имя файла
    private final StringBuilder fileName = new StringBuilder();

    // Сообщение об ошибке (пустое если нет ошибки)
    private String errorMessage = "";

    // Мигание курсора
    private int cursorTimer = 0;

    // Коллбэк — вызывается когда пользователь подтвердил имя
    // Возвращает true если имя валидно, false если занято
    private final SaveCallback onSave;

    // ============================================================
    // ИНТЕРФЕЙС КОЛЛБЭКА
    // ============================================================

    public interface SaveCallback {
        // Возвращает null если всё ок, или строку с ошибкой если имя занято
        String trySave(String fileName);
    }

    // ============================================================
    // КОНСТРУКТОР
    // ============================================================

    public SaveAsDialog(int screenW, int screenH, SaveCallback onSave) {
        super(
                "Сохранить как",
                screenW / 2 - DIALOG_W / 2,
                screenH / 2 - DIALOG_H / 2,
                DIALOG_W,
                DIALOG_H,
                screenW, screenH
        );
        this.onSave = onSave;
    }

    // ============================================================
    // РЕНДЕР СОДЕРЖИМОГО
    // ============================================================

    // Диалоги не сохраняются в сессии (временные окна)
    @Override
    public String windowType() { return "dialog"; }

    @Override
    protected void renderContent(GuiGraphics graphics, Font font,
                                 int mouseX, int mouseY) {
        int cx = getContentX() + PADDING;
        int cy = getContentY() + PADDING;
        int fw = getContentWidth() - PADDING * 2;

        // Подпись над полем
        graphics.drawString(font, "Имя файла:",
                cx, cy, COLOR_TEXT, false);

        // Поле ввода
        int fieldY = cy + 12;
        graphics.fill(cx, fieldY,
                cx + fw, fieldY + FIELD_H,
                COLOR_FIELD_BG);

        // Рамка поля (углублённая)
        graphics.fill(cx, fieldY, cx + fw, fieldY + 1,
                MTCColors.BORDER_DARK);
        graphics.fill(cx, fieldY, cx + 1, fieldY + FIELD_H,
                MTCColors.BORDER_DARK);
        graphics.fill(cx, fieldY + FIELD_H - 1, cx + fw, fieldY + FIELD_H,
                MTCColors.BORDER_LIGHT);
        graphics.fill(cx + fw - 1, fieldY, cx + fw, fieldY + FIELD_H,
                MTCColors.BORDER_LIGHT);

        // Текст в поле: имя + суффикс .txt
        String namePart = fileName.toString();
        String display  = namePart + ".txt";
        graphics.drawString(font, display,
                cx + 3, fieldY + (FIELD_H - 8) / 2,
                COLOR_TEXT, false);

        // Курсор — сразу после вводимого имени (перед .txt), мигает
        if (cursorTimer < 20) {
            int cursorX = cx + 3 + font.width(namePart);
            graphics.fill(cursorX, fieldY + 3,
                    cursorX + 1, fieldY + FIELD_H - 3,
                    COLOR_TEXT);
        }

        // Сообщение об ошибке
        if (!errorMessage.isEmpty()) {
            graphics.drawString(font, errorMessage,
                    cx, fieldY + FIELD_H + 6,
                    COLOR_ERROR, false);
        }

        // Кнопки OK и Отмена
        renderButtons(graphics, font, cx, cy, fw, mouseX, mouseY);
    }

    // Рисуем кнопки OK и Отмена
    private void renderButtons(GuiGraphics graphics, Font font,
                               int cx, int cy, int fw,
                               int mouseX, int mouseY) {
        int btnW    = 70;
        int btnH    = 20;
        int btnY    = getContentY() + getContentHeight() - btnH - PADDING;

        // Кнопка OK
        int okX = cx + fw / 2 - btnW - 4;
        renderButton(graphics, font, okX, btnY, btnW, btnH,
                "OK", mouseX, mouseY);

        // Кнопка Отмена
        int cancelX = cx + fw / 2 + 4;
        renderButton(graphics, font, cancelX, btnY, btnW, btnH,
                "Отмена", mouseX, mouseY);
    }

    // Рисуем одну кнопку в стиле Win95
    private void renderButton(GuiGraphics graphics, Font font,
                              int bx, int by, int bw, int bh,
                              String label, int mouseX, int mouseY) {
        boolean hovered = mouseX >= bx && mouseX <= bx + bw
                && mouseY >= by && mouseY <= by + bh;

        // Фон
        graphics.fill(bx, by, bx + bw, by + bh,
                hovered ? MTCColors.BUTTON_PRESSED_BG : MTCColors.BUTTON_BG);

        // 3D рамка
        graphics.fill(bx, by, bx + bw, by + 1,         MTCColors.BORDER_LIGHT);
        graphics.fill(bx, by, bx + 1,  by + bh,        MTCColors.BORDER_LIGHT);
        graphics.fill(bx, by + bh - 1, bx + bw, by + bh, MTCColors.BORDER_DARKEST);
        graphics.fill(bx + bw - 1, by, bx + bw, by + bh, MTCColors.BORDER_DARKEST);

        // Текст по центру
        int tw = font.width(label);
        graphics.drawString(font, label,
                bx + (bw - tw) / 2,
                by + (bh - 8) / 2,
                MTCColors.TEXT, false);
    }

    // ============================================================
    // TICK — мигание курсора
    // ============================================================

    public void tick() {
        cursorTimer++;
        if (cursorTimer > 40) cursorTimer = 0;
    }

    // ============================================================
    // ОБРАБОТКА КЛИКОВ
    // ============================================================

    @Override
    protected boolean onContentClicked(int mouseX, int mouseY, int button) {
        int cx   = getContentX() + PADDING;
        int fw   = getContentWidth() - PADDING * 2;
        int btnW = 70;
        int btnH = 20;
        int btnY = getContentY() + getContentHeight() - btnH - PADDING;

        // Клик на OK
        int okX = cx + fw / 2 - btnW - 4;
        if (mouseX >= okX && mouseX <= okX + btnW
                && mouseY >= btnY && mouseY <= btnY + btnH) {
            tryConfirm();
            return true;
        }

        // Клик на Отмена
        int cancelX = cx + fw / 2 + 4;
        if (mouseX >= cancelX && mouseX <= cancelX + btnW
                && mouseY >= btnY && mouseY <= btnY + btnH) {
            close();
            return true;
        }

        return true;
    }

    // ============================================================
    // ОБРАБОТКА КЛАВИШ
    // ============================================================

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        switch (keyCode) {
            // Enter — подтвердить
            case 257, 335 -> {
                tryConfirm();
                return true;
            }
            // Escape — отмена
            case 256 -> {
                close();
                return true;
            }
            // Backspace — удалить символ
            case 259 -> {
                if (fileName.length() > 0) {
                    fileName.deleteCharAt(fileName.length() - 1);
                    errorMessage = "";
                }
                cursorTimer = 0;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        // Запрещаем символы которые нельзя в имени файла
        if (isInvalidChar(c)) {
            errorMessage = "Нельзя использовать: \\ / : * ? \" < > |";
            return true;
        }

        // Максимум 30 символов
        if (fileName.length() < 30) {
            fileName.append(c);
            errorMessage = "";
            cursorTimer = 0;
        }
        return true;
    }

    // ============================================================
    // ЛОГИКА ПОДТВЕРЖДЕНИЯ
    // ============================================================

    private void tryConfirm() {
        String name = fileName.toString().trim();

        // Проверяем что имя не пустое
        if (name.isEmpty()) {
            errorMessage = "Имя файла не может быть пустым!";
            return;
        }

        // Передаём имя в коллбэк — он проверит занято ли
        String error = onSave.trySave(name);

        if (error != null) {
            // Имя занято или другая ошибка
            errorMessage = error;
        } else {
            // Всё ок — закрываем диалог
            close();
        }
    }

    // Проверяем запрещённые символы в имени файла
    private boolean isInvalidChar(char c) {
        return c == '\\' || c == '/' || c == ':'
                || c == '*'  || c == '?' || c == '"'
                || c == '<'  || c == '>' || c == '|';
    }
}
