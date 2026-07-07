// src/main/java/com/m1ght/mtc/client/gui/desktop/ContextMenu.java

package com.m1ght.mtc.client.gui.desktop;

import com.m1ght.mtc.client.gui.MTCColors;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public class ContextMenu {

    // ============================================================
    // КОНСТАНТЫ
    // ============================================================

    // Ширина меню
    private static final int MENU_W         = 160;

    // Высота одного пункта меню
    private static final int ITEM_H         = 18;

    // Высота разделителя
    private static final int SEPARATOR_H    = 6;

    // Горизонтальный отступ текста
    private static final int TEXT_PADDING_X = 8;

    // ============================================================
    // КЛАСС ОДНОГО ПУНКТА МЕНЮ
    // ============================================================

    public static class ContextMenuItem {

        // Текст пункта
        public final String label;

        // Действие при клике
        public final Runnable action;

        // Активен ли пункт (неактивные отображаются серым)
        public final boolean enabled;

        // Это разделитель?
        public final boolean isSeparator;

        // Конструктор обычного пункта
        public ContextMenuItem(String label, Runnable action, boolean enabled) {
            this.label       = label;
            this.action      = action;
            this.enabled     = enabled;
            this.isSeparator = false;
        }

        // Конструктор активного пункта
        public ContextMenuItem(String label, Runnable action) {
            this(label, action, true);
        }

        // Конструктор разделителя
        private ContextMenuItem() {
            this.label       = "";
            this.action      = null;
            this.enabled     = false;
            this.isSeparator = true;
        }

        // Фабричный метод для разделителя
        public static ContextMenuItem separator() {
            return new ContextMenuItem();
        }
    }

    // ============================================================
    // СОСТОЯНИЕ
    // ============================================================

    // Список пунктов меню
    private final List<ContextMenuItem> items = new ArrayList<>();

    // Позиция меню на экране
    private int x, y;

    // Размеры экрана — чтобы меню не вышло за границы
    private final int screenW;
    private final int screenH;

    // Открыто ли меню
    private boolean visible = false;

    // ============================================================
    // КОНСТРУКТОР
    // ============================================================

    public ContextMenu(int screenW, int screenH) {
        this.screenW = screenW;
        this.screenH = screenH;
    }

    // ============================================================
    // УПРАВЛЕНИЕ ПУНКТАМИ
    // ============================================================

    // Добавить пункт меню
    public ContextMenu addItem(String label, Runnable action) {
        items.add(new ContextMenuItem(label, action));
        return this; // чейнинг
    }

    // Добавить неактивный пункт
    public ContextMenu addItem(String label, Runnable action, boolean enabled) {
        items.add(new ContextMenuItem(label, action, enabled));
        return this;
    }

    // Добавить разделитель
    public ContextMenu addSeparator() {
        // Не добавляем разделитель если меню пустое или предыдущий тоже разделитель
        if (!items.isEmpty() && !items.get(items.size() - 1).isSeparator) {
            items.add(ContextMenuItem.separator());
        }
        return this;
    }

    // Очистить все пункты
    public ContextMenu clear() {
        items.clear();
        return this;
    }

    // ============================================================
    // ОТКРЫТИЕ И ЗАКРЫТИЕ
    // ============================================================

    // Открыть меню в указанной позиции
    public void show(int mouseX, int mouseY) {
        // Считаем высоту меню
        int menuH = getMenuHeight();

        // Корректируем позицию чтобы меню не вышло за экран
        this.x = mouseX + menuW() > screenW
                ? mouseX - menuW()
                : mouseX;
        this.y = mouseY + menuH > screenH
                ? mouseY - menuH
                : mouseY;

        this.visible = true;
    }

    // Закрыть меню
    public void hide() {
        visible = false;
    }

    // ============================================================
    // РЕНДЕР
    // ============================================================

    public void render(GuiGraphics graphics, Font font,
                       int mouseX, int mouseY) {
        if (!visible || items.isEmpty()) return;

        int menuH = getMenuHeight();

        // Тень меню
        graphics.fill(x + 3, y + 3,
                x + menuW() + 3, y + menuH + 3,
                MTCColors.SHADOW);

        // Фон меню
        graphics.fill(x, y, x + menuW(), y + menuH,
                MTCColors.WINDOW_BG);

        // Внешняя рамка
        graphics.fill(x, y, x + menuW(), y + 1,
                MTCColors.BORDER_LIGHT);
        graphics.fill(x, y, x + 1, y + menuH,
                MTCColors.BORDER_LIGHT);
        graphics.fill(x, y + menuH - 1, x + menuW(), y + menuH,
                MTCColors.BORDER_DARKEST);
        graphics.fill(x + menuW() - 1, y, x + menuW(), y + menuH,
                MTCColors.BORDER_DARKEST);

        // Рисуем пункты
        int itemY = y + 1;
        for (ContextMenuItem item : items) {
            if (item.isSeparator) {
                renderSeparator(graphics, itemY);
                itemY += SEPARATOR_H;
            } else {
                renderItem(graphics, font, item, itemY, mouseX, mouseY);
                itemY += ITEM_H;
            }
        }
    }

    // Рисуем один пункт меню
    private void renderItem(GuiGraphics graphics, Font font,
                            ContextMenuItem item, int itemY,
                            int mouseX, int mouseY) {
        boolean hovered = item.enabled
                && isOverItem(mouseX, mouseY, itemY);

        // Фон при наведении
        if (hovered) {
            graphics.fill(x + 1, itemY,
                    x + menuW() - 1, itemY + ITEM_H,
                    MTCColors.ICON_SELECTED);
        }

        // Текст пункта
        int textColor = !item.enabled
                ? MTCColors.TEXT_DISABLED    // серый если неактивен
                : hovered
                ? MTCColors.TEXT_LIGHT   // светлый при наведении
                : MTCColors.TEXT;        // обычный

        graphics.drawString(font, item.label,
                x + TEXT_PADDING_X,
                itemY + (ITEM_H - 8) / 2,
                textColor, false);
    }

    // Рисуем разделитель
    private void renderSeparator(GuiGraphics graphics, int itemY) {
        int sepY = itemY + SEPARATOR_H / 2;
        graphics.fill(x + 4, sepY,
                x + menuW() - 4, sepY + 1,
                MTCColors.BORDER_DARK);
        graphics.fill(x + 4, sepY + 1,
                x + menuW() - 4, sepY + 2,
                MTCColors.BORDER_LIGHT);
    }

    // ============================================================
    // ОБРАБОТКА КЛИКОВ
    // ============================================================

    // Возвращает true если клик был обработан меню
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!visible) return false;

        int mx = (int) mouseX;
        int my = (int) mouseY;

        // Клик вне меню — закрываем
        if (mx < x || mx > x + menuW()
                || my < y || my > y + getMenuHeight()) {
            hide();
            return false;
        }

        // Ищем по какому пункту кликнули
        if (button == 0) { // ЛКМ
            int itemY = y + 1;
            for (ContextMenuItem item : items) {
                if (item.isSeparator) {
                    itemY += SEPARATOR_H;
                    continue;
                }

                if (item.enabled && isOverItem(mx, my, itemY)) {
                    hide();
                    item.action.run();
                    return true;
                }

                itemY += ITEM_H;
            }
        }

        return true; // Клик внутри меню — поглощаем в любом случае
    }

    // ============================================================
    // ВСПОМОГАТЕЛЬНЫЕ
    // ============================================================

    // Курсор над пунктом меню
    private boolean isOverItem(int mx, int my, int itemY) {
        return mx >= x && mx <= x + menuW()
                && my >= itemY && my <= itemY + ITEM_H;
    }

    // Высота всего меню
    private int getMenuHeight() {
        int h = 2; // отступы сверху и снизу
        for (ContextMenuItem item : items) {
            h += item.isSeparator ? SEPARATOR_H : ITEM_H;
        }
        return h;
    }

    // Ширина меню
    private int menuW() {
        return MENU_W;
    }

    // ============================================================
    // ГЕТТЕРЫ
    // ============================================================

    public boolean isVisible() { return visible; }
}