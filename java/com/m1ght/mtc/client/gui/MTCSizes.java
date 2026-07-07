// src/main/java/com/m1ght/mtc/client/gui/MTCSizes.java

package com.m1ght.mtc.client.gui;

public class MTCSizes {

    // ============================================================
    // ПАНЕЛЬ ЗАДАЧ
    // ============================================================

    // Высота панели задач внизу экрана
    public static final int TASKBAR_HEIGHT       = 28;

    // Ширина кнопки Пуск
    public static final int START_BUTTON_W       = 54;

    // Высота кнопки Пуск
    public static final int START_BUTTON_H       = 22;

    // Отступ кнопки Пуск от краёв панели задач
    public static final int START_BUTTON_MARGIN  = 3;

    // Ширина секции часов справа
    public static final int CLOCK_W              = 60;

    // Ширина одной кнопки открытого приложения в панели задач
    public static final int TASKBAR_APP_BTN_W    = 120;

    // Отступ между кнопками приложений
    public static final int TASKBAR_APP_BTN_GAP  = 2;

    // ============================================================
    // ИКОНКИ НА РАБОЧЕМ СТОЛЕ
    // ============================================================

    // Размер иконки (квадрат) — будет заменён на текстуру 32x32
    public static final int ICON_SIZE            = 32;

    // Высота подписи под иконкой (уменьшена — текст занимает ~9px)
    public static final int ICON_LABEL_H         = 10;

    // Горизонтальный отступ между иконками (уменьшен вдвое — больше места под иконки)
    public static final int ICON_GAP_X           = 8;

    // Вертикальный отступ между иконками (минимальный — иконки плотнее по вертикали)
    public static final int ICON_GAP_Y           = 2;

    // Отступ иконок от левого края экрана
    public static final int ICON_MARGIN_LEFT     = 10;

    // Отступ иконок от верхнего края экрана (уменьшен — больше рядов влезает)
    public static final int ICON_MARGIN_TOP      = 2;

    // Полная высота одной иконки с подписью
    public static final int ICON_TOTAL_H         = ICON_SIZE + ICON_LABEL_H + 4;

    // Полная ширина одной иконки с отступом
    public static final int ICON_TOTAL_W         = ICON_SIZE + ICON_GAP_X;

    // ============================================================
    // ОКНА
    // ============================================================

    // Высота заголовка окна
    public static final int WINDOW_TITLE_H       = 20;

    // Размер кнопок закрыть/свернуть/развернуть
    public static final int WINDOW_BTN_SIZE      = 16;

    // Отступ кнопок от края заголовка
    public static final int WINDOW_BTN_MARGIN    = 2;

    // Минимальная ширина окна
    public static final int WINDOW_MIN_W         = 200;

    // Минимальная высота окна
    public static final int WINDOW_MIN_H         = 150;

    // Толщина рамки окна
    public static final int WINDOW_BORDER        = 2;

    // Отступ содержимого внутри окна
    public static final int WINDOW_PADDING       = 4;

    // ============================================================
    // МЕНЮ ПУСК
    // ============================================================

    // Ширина меню Пуск
    public static final int START_MENU_W         = 180;

    // Высота одного пункта меню
    public static final int START_MENU_ITEM_H    = 22;

    // Отступ текста внутри пункта меню
    public static final int START_MENU_PADDING   = 10;

    // Ширина левой декоративной полосы в меню Пуск
    public static final int START_MENU_STRIP_W   = 20;
}
