package com.m1ght.mtc.util;

public class MTCConstants {

    // ============================================================
    // СЕТЬ / ВЗАИМОДЕЙСТВИЕ
    // ============================================================

    // Максимальная дистанция (в блоках), с которой игрок может взаимодействовать
    // с компьютером по сети. Защита от пакетов с произвольной позицией.
    public static final double MAX_INTERACT_DISTANCE = 8.0;

    // Квадрат максимальной дистанции — для сравнения без извлечения корня
    public static final double MAX_INTERACT_DISTANCE_SQR =
            MAX_INTERACT_DISTANCE * MAX_INTERACT_DISTANCE;

    // ============================================================
    // ПРОВОДА / РАЗЪЁМЫ
    // ============================================================

    // Максимальная дистанция между двумя концами провода (в блоках)
    public static final double MAX_WIRE_DISTANCE = 2.0;

    // Квадрат максимальной дистанции провода — для distSqr
    public static final double MAX_WIRE_DISTANCE_SQR =
            MAX_WIRE_DISTANCE * MAX_WIRE_DISTANCE;

    // Допуск (раздувание) хитбокса разъёма при проверке клика
    public static final double CONNECTOR_HITBOX_INFLATE = 0.03;

    // ============================================================
    // ФАЙЛОВАЯ СИСТЕМА — ЛИМИТЫ (защита от потери данных и абуза сети)
    // ============================================================

    // Максимальная длина содержимого одного файла (символов).
    // Щедро для текста, но защищает от гигантских файлов в одном пакете.
    public static final int MAX_FILE_CONTENT_LENGTH = 64 * 1024; // 64K символов

    // Максимальный размер всей файловой системы при отправке (байт NBT).
    // Если превышен — сохранение отклоняется, чтобы не словить обрезанный пакет.
    public static final int MAX_FILESYSTEM_BYTES = 1024 * 1024;  // 1 МБ

    // Максимальная глубина вложенности папок (защита от переполнения стека
    // при рекурсивной загрузке NBT с подделанной структурой).
    public static final int MAX_FOLDER_DEPTH = 64;

    // Максимальная длина имени файла/папки (символов)
    public static final int MAX_NAME_LENGTH = 64;

    // Символы, запрещённые в именах файлов/папок (ломают пути вида "a/b/c")
    public static final String ILLEGAL_NAME_CHARS = "/\\:*?\"<>|";

    // ============================================================
    // ИНТЕРНЕТ — ЛИМИТЫ
    // ============================================================

    // Максимальная длина адреса сайта (домена)
    public static final int MAX_SITE_ADDRESS_LENGTH = 64;

    // Максимальная длина заголовка сайта
    public static final int MAX_SITE_TITLE_LENGTH = 128;

    // Максимальная длина содержимого сайта (символов)
    public static final int MAX_SITE_CONTENT_LENGTH = 32 * 1024; // 32K символов

    // Разрешённые символы в адресе сайта (буквы/цифры/точка/дефис)
    public static String sanitizeAddress(String raw) {
        if (raw == null) return "";
        StringBuilder sb = new StringBuilder();
        for (char c : raw.toLowerCase().toCharArray()) {
            boolean ok = (c >= 'a' && c <= 'z')
                    || (c >= '0' && c <= '9')
                    || c == '.' || c == '-' || c == '_';
            if (ok) sb.append(c);
            if (sb.length() >= MAX_SITE_ADDRESS_LENGTH) break;
        }
        return sb.toString();
    }
}
