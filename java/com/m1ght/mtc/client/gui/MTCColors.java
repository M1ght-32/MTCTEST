// src/main/java/com/m1ght/mtc/client/gui/MTCColors.java

package com.m1ght.mtc.client.gui;

public class MTCColors {

    // ============================================================
    // ФОНЫ
    // ============================================================

    // Фон рабочего стола — будет заменён на текстуру
    public static final int DESKTOP_BG            = 0xFF008080;

    // Фон панели задач
    public static final int TASKBAR_BG            = 0xFFC0C0C0;

    // Фон окна
    public static final int WINDOW_BG             = 0xFFC0C0C0;

    // Фон содержимого окна (рабочая область)
    public static final int WINDOW_CONTENT_BG     = 0xFFFFFFFF;

    // ============================================================
    // ЗАГОЛОВОК ОКНА
    // ============================================================

    // Заголовок активного окна — синий градиент как в Win95
    public static final int TITLE_ACTIVE_LEFT     = 0xFF000080;
    public static final int TITLE_ACTIVE_RIGHT    = 0xFF1084D0;

    // Заголовок неактивного окна
    public static final int TITLE_INACTIVE_LEFT   = 0xFF808080;
    public static final int TITLE_INACTIVE_RIGHT  = 0xFFC0C0C0;

    // Текст в заголовке активного окна
    public static final int TITLE_TEXT_ACTIVE     = 0xFFFFFFFF;

    // Текст в заголовке неактивного окна
    public static final int TITLE_TEXT_INACTIVE   = 0xFFC0C0C0;

    // ============================================================
    // UI ЭЛЕМЕНТЫ
    // ============================================================

    // Светлая грань (3D эффект Win95 — верх/лево)
    public static final int BORDER_LIGHT          = 0xFFFFFFFF;

    // Тёмная грань (3D эффект Win95 — низ/право)
    public static final int BORDER_DARK           = 0xFF808080;

    // Самая тёмная грань
    public static final int BORDER_DARKEST        = 0xFF000000;

    // Фон кнопки
    public static final int BUTTON_BG             = 0xFFC0C0C0;

    // Фон нажатой кнопки
    public static final int BUTTON_PRESSED_BG     = 0xFFB0B0B0;

    // ============================================================
    // ТЕКСТ
    // ============================================================

    // Основной текст
    public static final int TEXT                  = 0xFF000000;

    // Текст на тёмном фоне
    public static final int TEXT_LIGHT            = 0xFFFFFFFF;

    // Неактивный текст
    public static final int TEXT_DISABLED         = 0xFF808080;

    // ============================================================
    // ИКОНКИ И ВЫДЕЛЕНИЕ
    // ============================================================

    // Выделение иконки
    public static final int ICON_SELECTED         = 0xFF000080;

    // Текст подписи иконки
    public static final int ICON_LABEL            = 0xFFFFFFFF;

    // Текст выделенной иконки
    public static final int ICON_LABEL_SELECTED   = 0xFFFFFFFF;

    // ============================================================
    // СИСТЕМНЫЕ
    // ============================================================

    // Красный — для ошибок
    public static final int ERROR                 = 0xFFFF0000;

    // Полупрозрачный чёрный — тень
    public static final int SHADOW                = 0x88000000;

    // Hover эффект
    public static final int HOVER                 = 0x33000080;
}