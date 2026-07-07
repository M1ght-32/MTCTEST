// src/main/java/com/m1ght/mtc/common/filesystem/MFile.java

package com.m1ght.mtc.common.filesystem;

import com.m1ght.mtc.util.MTCConstants;
import net.minecraft.nbt.CompoundTag;

public class MFile {

    // ============================================================
    // ПОДДЕРЖИВАЕМЫЕ РАСШИРЕНИЯ
    // ============================================================

    public enum Extension {
        TXT  (".txt",  "Текстовый документ"),
        DOC  (".doc",  "Документ"),        // TODO: редактор документов
        BAT  (".bat",  "Пакетный файл"),   // TODO: CMD скрипты
        EXE  (".exe",  "Программа"),       // TODO: запускаемые программы
        SITE (".site", "Сайт"),            // TODO: внутренний интернет
        UNKNOWN("",    "Файл");            // неизвестное расширение

        // Строковое представление расширения
        public final String ext;

        // Описание для проводника
        public final String description;

        Extension(String ext, String description) {
            this.ext         = ext;
            this.description = description;
        }

        // Получить Extension по строке ".txt" -> TXT
        public static Extension fromString(String ext) {
            for (Extension e : values()) {
                if (e.ext.equalsIgnoreCase(ext)) return e;
            }
            return UNKNOWN;
        }
    }

    // ============================================================
    // ПОЛЯ ФАЙЛА
    // ============================================================

    // Имя файла без расширения
    private String name;

    // Расширение файла
    private Extension extension;

    // Содержимое файла (текст)
    // TODO: для .exe и .bat будет другой формат
    private String content;

    // Дата создания (миллисекунды)
    private long createdAt;

    // Дата последнего изменения (миллисекунды)
    private long modifiedAt;

    // ============================================================
    // ПОЗИЦИЯ НА РАБОЧЕМ СТОЛЕ
    // ============================================================

    // Колонка/ряд иконки на сетке рабочего стола.
    // -1 означает «позиция не задана» — иконка будет авторазложена.
    private int deskCol = -1;
    private int deskRow = -1;

    // ============================================================
    // КОНСТРУКТОРЫ
    // ============================================================

    // Создать новый пустой файл
    public MFile(String name, Extension extension) {
        this.name       = name;
        this.extension  = extension;
        this.content    = "";
        this.createdAt  = System.currentTimeMillis();
        this.modifiedAt = this.createdAt;
    }

    // Создать файл с содержимым
    public MFile(String name, Extension extension, String content) {
        this.name       = name;
        this.extension  = extension;
        this.content    = content;
        this.createdAt  = System.currentTimeMillis();
        this.modifiedAt = this.createdAt;
    }

    // ============================================================
    // РАБОТА С СОДЕРЖИМЫМ
    // ============================================================

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content    = content;
        this.modifiedAt = System.currentTimeMillis();
    }

    // ============================================================
    // УТИЛИТЫ
    // ============================================================

    // Полное имя файла с расширением: "readme.txt"
    public String getFullName() {
        return name + extension.ext;
    }

    // Размер файла в байтах (длина текста в UTF-8)
    public int getSizeBytes() {
        try {
            return content.getBytes("UTF-8").length;
        } catch (Exception e) {
            return content.length();
        }
    }

    // Размер файла в читаемом виде: "1.2 KB"
    public String getSizeFormatted() {
        int bytes = getSizeBytes();
        if (bytes < 1024) {
            return bytes + " B";
        } else if (bytes < 1024 * 1024) {
            return String.format("%.1f KB", bytes / 1024.0);
        } else {
            return String.format("%.1f MB", bytes / (1024.0 * 1024.0));
        }
    }

    // ============================================================
    // NBT — сохранение и загрузка
    // ============================================================

    // Сохранить файл в NBT
    public CompoundTag toNBT() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Name",       name);
        tag.putString("Extension",  extension.ext);
        tag.putString("Content",    content);
        tag.putLong("CreatedAt",    createdAt);
        tag.putLong("ModifiedAt",   modifiedAt);
        tag.putInt("DeskCol",       deskCol);
        tag.putInt("DeskRow",       deskRow);
        return tag;
    }

    // Загрузить файл из NBT
    public static MFile fromNBT(CompoundTag tag) {
        String    name      = tag.getString("Name");
        Extension ext       = Extension.fromString(tag.getString("Extension"));
        String    content   = tag.getString("Content");
        long      createdAt = tag.getLong("CreatedAt");
        long      modifiedAt = tag.getLong("ModifiedAt");

        MFile file       = new MFile(name, ext, content);
        file.createdAt   = createdAt;
        file.modifiedAt  = modifiedAt;
        // Позиция на столе: если тега нет — остаётся -1 (не задана)
        file.deskCol     = tag.contains("DeskCol") ? tag.getInt("DeskCol") : -1;
        file.deskRow     = tag.contains("DeskRow") ? tag.getInt("DeskRow") : -1;
        return file;
    }

    /**
     * Безопасная загрузка из NBT (для пакетов с клиента).
     * Чистит имя от запрещённых символов и обрезает контент по лимиту.
     */
    public static MFile fromNBTSafe(CompoundTag tag) {
        String    rawName   = tag.getString("Name");
        Extension ext       = Extension.fromString(tag.getString("Extension"));
        String    content   = tag.getString("Content");

        // Чистим имя и обрезаем контент по лимитам
        String name = sanitizeName(rawName);
        if (name.isEmpty()) name = "file";
        if (content.length() > MTCConstants.MAX_FILE_CONTENT_LENGTH) {
            content = content.substring(0, MTCConstants.MAX_FILE_CONTENT_LENGTH);
        }

        MFile file      = new MFile(name, ext, content);
        file.createdAt  = tag.getLong("CreatedAt");
        file.modifiedAt = tag.getLong("ModifiedAt");
        file.deskCol    = tag.contains("DeskCol") ? tag.getInt("DeskCol") : -1;
        file.deskRow    = tag.contains("DeskRow") ? tag.getInt("DeskRow") : -1;
        return file;
    }

    // ============================================================
    // ВАЛИДАЦИЯ ИМЁН
    // ============================================================

    /**
     * Очищает имя файла/папки: убирает запрещённые символы (которые ломают
     * пути вида "a/b/c") и обрезает по максимальной длине.
     */
    public static String sanitizeName(String raw) {
        if (raw == null) return "";
        StringBuilder sb = new StringBuilder();
        for (char c : raw.toCharArray()) {
            if (MTCConstants.ILLEGAL_NAME_CHARS.indexOf(c) >= 0) continue;
            if (c < 0x20) continue; // управляющие символы
            sb.append(c);
            if (sb.length() >= MTCConstants.MAX_NAME_LENGTH) break;
        }
        return sb.toString().trim();
    }

    /** Проверяет, допустимо ли имя (без запрещённых символов и не пустое). */
    public static boolean isValidName(String name) {
        if (name == null || name.trim().isEmpty()) return false;
        if (name.length() > MTCConstants.MAX_NAME_LENGTH) return false;
        for (char c : name.toCharArray()) {
            if (MTCConstants.ILLEGAL_NAME_CHARS.indexOf(c) >= 0) return false;
            if (c < 0x20) return false;
        }
        return true;
    }

    // ============================================================
    // ГЕТТЕРЫ И СЕТТЕРЫ
    // ============================================================

    public String    getName()       { return name; }
    public Extension getExtension()  { return extension; }
    public long      getCreatedAt()  { return createdAt; }
    public long      getModifiedAt() { return modifiedAt; }

    public void setName(String name) {
        this.name       = name;
        this.modifiedAt = System.currentTimeMillis();
    }

    // ============================================================
    // ПОЗИЦИЯ НА РАБОЧЕМ СТОЛЕ
    // ============================================================

    public int  getDeskCol()       { return deskCol; }
    public int  getDeskRow()       { return deskRow; }
    public boolean hasDeskPos()    { return deskCol >= 0 && deskRow >= 0; }

    // Установить позицию иконки на сетке рабочего стола
    public void setDeskPos(int col, int row) {
        this.deskCol = col;
        this.deskRow = row;
    }

    // Сбросить позицию (иконка будет авторазложена)
    public void clearDeskPos() {
        this.deskCol = -1;
        this.deskRow = -1;
    }
}
