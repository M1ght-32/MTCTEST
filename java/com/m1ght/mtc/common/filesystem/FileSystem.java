// src/main/java/com/m1ght/mtc/common/filesystem/FileSystem.java

package com.m1ght.mtc.common.filesystem;

import net.minecraft.nbt.CompoundTag;

public class FileSystem {

    // ============================================================
    // КОРНЕВАЯ ПАПКА
    // ============================================================

    // Корень файловой системы — аналог "C:\"
    private MFolder root;

    // ============================================================
    // СИСТЕМНЫЕ ПАПКИ (пути)
    // ============================================================

    public static final String FOLDER_DOCUMENTS = "Documents";
    public static final String FOLDER_DESKTOP   = "Desktop";
    public static final String FOLDER_SYSTEM    = "System";

    // ============================================================
    // КОНСТРУКТОР
    // ============================================================

    public FileSystem() {
        // Создаём файловую систему с нуля
        root = new MFolder("C:");
        initDefaultFolders();
    }

    // Создаём папки по умолчанию при первом запуске
    private void initDefaultFolders() {
        root.addFolder(new MFolder(FOLDER_DOCUMENTS));
        root.addFolder(new MFolder(FOLDER_DESKTOP));

        // Системная папка с системным файлом
        MFolder system = new MFolder(FOLDER_SYSTEM);
        system.addFile(new MFile("wallos", MFile.Extension.TXT,
                "WallOS 89 — System File. Do not delete."));
        root.addFolder(system);
    }

    // ============================================================
    // НАВИГАЦИЯ ПО ПУТЯМ
    // ============================================================

    // Получить папку по пути "Documents/MyFolder"
    // Возвращает null если папка не найдена
    public MFolder getFolder(String path) {
        if (path == null || path.isEmpty() || path.equals("C:")) {
            return root;
        }

        // Разбиваем путь на части
        String[] parts  = path.split("/");
        MFolder current = root;

        for (String part : parts) {
            if (part.isEmpty()) continue;
            current = current.findFolder(part);
            if (current == null) return null;
        }

        return current;
    }

    // Получить файл по пути "Documents/readme.txt"
    public MFile getFile(String path) {
        if (path == null || !path.contains("/")) return null;

        // Разделяем путь папки и имя файла
        int lastSlash    = path.lastIndexOf('/');
        String folderPath = path.substring(0, lastSlash);
        String fileName   = path.substring(lastSlash + 1);

        MFolder folder = getFolder(folderPath);
        if (folder == null) return null;

        return folder.findFile(fileName);
    }

    // ============================================================
    // СОЗДАНИЕ
    // ============================================================

    // Создать файл по пути "Documents/readme.txt"
    // Возвращает созданный файл или null если папка не существует
    public MFile createFile(String folderPath, String name,
                            MFile.Extension extension) {
        MFolder folder = getFolder(folderPath);
        if (folder == null) return null;

        // Проверяем что файл с таким именем не существует
        String fullName = name + extension.ext;
        if (folder.hasFile(fullName)) return null;

        MFile file = new MFile(name, extension);
        folder.addFile(file);
        return file;
    }

    // Создать папку по пути "Documents/MyFolder"
    // Возвращает созданную папку или null если родитель не существует
    public MFolder createFolder(String parentPath, String name) {
        MFolder parent = getFolder(parentPath);
        if (parent == null) return null;

        // Проверяем что папка с таким именем не существует
        if (parent.hasFolder(name)) return null;

        MFolder folder = new MFolder(name);
        parent.addFolder(folder);
        return folder;
    }

    // ============================================================
    // УДАЛЕНИЕ
    // ============================================================

    // Удалить файл по пути "Documents/readme.txt"
    public boolean deleteFile(String path) {
        if (!path.contains("/")) return false;

        int lastSlash     = path.lastIndexOf('/');
        String folderPath = path.substring(0, lastSlash);
        String fileName   = path.substring(lastSlash + 1);

        MFolder folder = getFolder(folderPath);
        if (folder == null) return false;

        return folder.removeFile(fileName);
    }

    // Удалить папку по пути "Documents/MyFolder"
    public boolean deleteFolder(String path) {
        if (!path.contains("/")) return false;

        int lastSlash      = path.lastIndexOf('/');
        String parentPath  = path.substring(0, lastSlash);
        String folderName  = path.substring(lastSlash + 1);

        MFolder parent = getFolder(parentPath);
        if (parent == null) return false;

        return parent.removeFolder(folderName);
    }

    // ============================================================
    // СТАТИСТИКА
    // ============================================================

    // Общий размер всех файлов в байтах
    public int getTotalSizeBytes() {
        return root.getTotalSizeBytes();
    }

    // Общий размер в читаемом виде
    public String getTotalSizeFormatted() {
        int bytes = getTotalSizeBytes();
        if (bytes < 1024) {
            return bytes + " B";
        } else if (bytes < 1024 * 1024) {
            return String.format("%.1f KB", bytes / 1024.0);
        } else {
            return String.format("%.1f MB", bytes / (1024.0 * 1024.0));
        }
    }

    // Общее количество файлов
    public int getTotalFileCount() {
        return root.getTotalFileCount();
    }

    // ============================================================
    // NBT — сохранение и загрузка
    // ============================================================

    // Сохранить всю файловую систему в NBT
    public CompoundTag toNBT() {
        CompoundTag tag = new CompoundTag();
        tag.put("Root", root.toNBT());
        return tag;
    }

    // Загрузить файловую систему из NBT
    public static FileSystem fromNBT(CompoundTag tag) {
        FileSystem fs = new FileSystem();

        if (tag.contains("Root")) {
            // Загружаем существующую файловую систему
            fs.root = MFolder.fromNBT(tag.getCompound("Root"));
        }
        // Если NBT пустой — оставляем дефолтную структуру

        return fs;
    }

    /**
     * Безопасная загрузка из NBT для пакетов, пришедших с клиента.
     *
     * В отличие от {@link #fromNBT}, ограничивает глубину вложенности,
     * длину имён и размер контента (защита от подделанных/огромных данных,
     * которые могли бы уронить сервер или привести к потере данных).
     *
     * Возвращает null, если структура повреждена или превышает лимиты.
     */
    public static FileSystem fromNBTSafe(CompoundTag tag) {
        if (tag == null) return null;

        FileSystem fs = new FileSystem();

        if (tag.contains("Root")) {
            try {
                MFolder loaded = MFolder.fromNBTSafe(tag.getCompound("Root"), 0);
                if (loaded == null) return null;
                fs.root = loaded;
            } catch (Exception e) {
                // Любая ошибка разбора — считаем пакет недоверенным
                return null;
            }
        }

        return fs;
    }

    // ============================================================
    // ГЕТТЕР КОРНЕВОЙ ПАПКИ
    // ============================================================

    public MFolder getRoot() {
        return root;
    }
}
