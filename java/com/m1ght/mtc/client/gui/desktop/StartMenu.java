// src/main/java/com/m1ght/mtc/client/gui/desktop/StartMenu.java

package com.m1ght.mtc.client.gui.desktop;

import com.m1ght.mtc.client.gui.MTCColors;
import com.m1ght.mtc.client.gui.MTCSizes;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public class StartMenu {

    // ============================================================
    // ПУНКТЫ МЕНЮ
    // ============================================================

    public enum MenuItemType {
        NOTEPAD,        // Блокнот
        MY_COMPUTER,    // Мой компьютер
        BROWSER,        // Браузер
        NEW_TXT,        // Создать текстовый файл
        SEPARATOR,      // Разделитель
        SHUTDOWN        // Выключить компьютер
    }

    // Один пункт меню
    private static class MenuItem {
        final MenuItemType type;
        final String label;

        MenuItem(MenuItemType type, String label) {
            this.type  = type;
            this.label = label;
        }
    }

    // ============================================================
    // СЛУШАТЕЛЬ
    // ============================================================

    public interface StartMenuListener {
        void onMenuItemClick(MenuItemType type);
    }

    // ============================================================
    // СОСТОЯНИЕ
    // ============================================================

    private final List<MenuItem> items = new ArrayList<>();
    private final StartMenuListener listener;

    private final int screenW;
    private final int screenH;

    // ============================================================
    // КОНСТРУКТОР
    // ============================================================

    public StartMenu(int screenW, int screenH, StartMenuListener listener) {
        this.screenW  = screenW;
        this.screenH  = screenH;
        this.listener = listener;
        initItems();
    }

    // Наполняем меню пунктами
    private void initItems() {
        items.add(new MenuItem(MenuItemType.MY_COMPUTER,  "Мой компьютер"));
        items.add(new MenuItem(MenuItemType.NOTEPAD,      "Блокнот"));
        items.add(new MenuItem(MenuItemType.BROWSER,      "Браузер"));
        items.add(new MenuItem(MenuItemType.NEW_TXT,      "Создать текстовый файл"));
        items.add(new MenuItem(MenuItemType.SEPARATOR,    ""));
        items.add(new MenuItem(MenuItemType.SHUTDOWN,     "Выключить"));
    }

    // ============================================================
    // РЕНДЕР
    // ============================================================

    public void render(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        int menuH  = getMenuHeight();
        int menuX  = 0;
        int menuY  = screenH - MTCSizes.TASKBAR_HEIGHT - menuH;

        // Тень меню
        graphics.fill(menuX + 4, menuY + 4,
                menuX + MTCSizes.START_MENU_W + 4,
                menuY + menuH + 4,
                MTCColors.SHADOW);

        // Фон меню
        graphics.fill(menuX, menuY,
                menuX + MTCSizes.START_MENU_W,
                menuY + menuH,
                MTCColors.WINDOW_BG);

        // 3D рамка меню
        graphics.fill(menuX, menuY,
                menuX + MTCSizes.START_MENU_W, menuY + 1,
                MTCColors.BORDER_LIGHT);
        graphics.fill(menuX, menuY,
                menuX + 1, menuY + menuH,
                MTCColors.BORDER_LIGHT);
        graphics.fill(menuX, menuY + menuH - 1,
                menuX + MTCSizes.START_MENU_W, menuY + menuH,
                MTCColors.BORDER_DARKEST);
        graphics.fill(menuX + MTCSizes.START_MENU_W - 1, menuY,
                menuX + MTCSizes.START_MENU_W, menuY + menuH,
                MTCColors.BORDER_DARKEST);

        // Левая декоративная полоса (как в Win95)
        graphics.fill(menuX + 1, menuY + 1,
                menuX + MTCSizes.START_MENU_STRIP_W,
                menuY + menuH - 1,
                MTCColors.TITLE_ACTIVE_LEFT);

        // Пункты меню
        int itemY = menuY + 1;
        for (MenuItem item : items) {
            renderMenuItem(graphics, font, item,
                    menuX, itemY, mouseX, mouseY);
            itemY += item.type == MenuItemType.SEPARATOR
                    ? 6
                    : MTCSizes.START_MENU_ITEM_H;
        }
    }

    // Один пункт меню
    private void renderMenuItem(GuiGraphics graphics, Font font,
                                MenuItem item, int menuX, int itemY,
                                int mouseX, int mouseY) {
        if (item.type == MenuItemType.SEPARATOR) {
            // Разделитель
            int sepY = itemY + 3;
            graphics.fill(menuX + MTCSizes.START_MENU_STRIP_W + 4, sepY,
                    menuX + MTCSizes.START_MENU_W - 4, sepY + 1,
                    MTCColors.BORDER_DARK);
            graphics.fill(menuX + MTCSizes.START_MENU_STRIP_W + 4, sepY + 1,
                    menuX + MTCSizes.START_MENU_W - 4, sepY + 2,
                    MTCColors.BORDER_LIGHT);
            return;
        }

        boolean hovered = isOverItem(mouseX, mouseY, menuX, itemY, item);

        // Фон при наведении
        if (hovered) {
            graphics.fill(
                    menuX + MTCSizes.START_MENU_STRIP_W,
                    itemY,
                    menuX + MTCSizes.START_MENU_W - 1,
                    itemY + MTCSizes.START_MENU_ITEM_H,
                    MTCColors.ICON_SELECTED
            );
        }

        // Текст пункта меню
        int textColor = hovered ? MTCColors.TEXT_LIGHT : MTCColors.TEXT;
        graphics.drawString(font, item.label,
                menuX + MTCSizes.START_MENU_STRIP_W + MTCSizes.START_MENU_PADDING,
                itemY + (MTCSizes.START_MENU_ITEM_H - 8) / 2,
                textColor, false);
    }

    // ============================================================
    // ОБРАБОТКА КЛИКОВ
    // ============================================================

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int mx = (int) mouseX;
        int my = (int) mouseY;

        int menuH = getMenuHeight();
        int menuX = 0;
        int menuY = screenH - MTCSizes.TASKBAR_HEIGHT - menuH;

        // Клик вне меню
        if (mx < menuX || mx > menuX + MTCSizes.START_MENU_W
                || my < menuY || my > menuY + menuH) {
            return false;
        }

        // Ищем на какой пункт кликнули
        int itemY = menuY + 1;
        for (MenuItem item : items) {
            if (item.type == MenuItemType.SEPARATOR) {
                itemY += 6;
                continue;
            }

            if (isOverItem(mx, my, menuX, itemY, item)) {
                listener.onMenuItemClick(item.type);
                return true;
            }

            itemY += MTCSizes.START_MENU_ITEM_H;
        }

        return true; // Клик на меню — поглощаем
    }

    // ============================================================
    // ВСПОМОГАТЕЛЬНЫЕ
    // ============================================================

    // Общая высота меню
    private int getMenuHeight() {
        int h = 2;
        for (MenuItem item : items) {
            h += item.type == MenuItemType.SEPARATOR
                    ? 6
                    : MTCSizes.START_MENU_ITEM_H;
        }
        return h;
    }

    // Курсор над пунктом меню
    private boolean isOverItem(int mx, int my, int menuX, int itemY, MenuItem item) {
        return mx >= menuX + MTCSizes.START_MENU_STRIP_W
                && mx <= menuX + MTCSizes.START_MENU_W
                && my >= itemY
                && my <= itemY + MTCSizes.START_MENU_ITEM_H;
    }
}
