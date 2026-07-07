// src/main/java/com/m1ght/mtc/common/filesystem/MFolder.java

package com.m1ght.mtc.common.filesystem;

import com.m1ght.mtc.util.MTCConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

public class MFolder {

    // ============================================================
    // ПОЛЯ ПАПКИ
    // ============================================================

    // Имя папки
    private String name;

    // Дата создания
    private long createdAt;

    // Вложенные папки
    private final List<MFolder> subFolders = new ArrayList<>();

    // Файлы в этой папке
    private final List<MFile> files = new ArrayList<>();

    // ============================================================
    // КОНСТРУКТОР
    // ============================================================

    public MFolder(String name) {
        this.name      = name;
        this.createdAt = System.currentTimeMillis();
    }

    // ============================================================
    // РАБОТА С ФАЙЛАМИ
    // ============================================================

    // Добавить файл в папку
    public void addFile(MFile file) {
        files.add(file);
    }

    // Удалить файл по имени
    public boolean removeFile(String fullName) {
        return files.removeIf(f -> f.getFullName().equalsIgnoreCase(fullName));
    }

    // Найти файл по полному имени ("readme.txt")
    public MFile findFile(String fullName) {
        for (MFile file : files) {
            if (file.getFullName().equalsIgnoreCase(fullName)) {
                return file;
            }
        }
        return null;
    }

    // Проверить существует ли файл
    public boolean hasFile(String fullName) {
        return findFile(fullName) != null;
    }

    // ============================================================
    // РАБОТА С ПАПКАМИ
    // ============================================================

    // Добавить вложенную папку
    public void addFolder(MFolder folder) {
        subFolders.add(folder);
    }

    // Удалить вложенную папку по имени
    public boolean removeFolder(String name) {
        return subFolders.removeIf(f -> f.getName().equalsIgnoreCase(name));
    }

    // Найти вложенную папку по имени
    public MFolder findFolder(String name) {
        for (MFolder folder : subFolders) {
            if (folder.getName().equalsIgnoreCase(name)) {
                return folder;
            }
        }
        return null;
    }

    // Проверить существует ли папка
    public boolean hasFolder(String name) {
        return findFolder(name) != null;
    }

    // ============================================================
    // УТИЛИТЫ
    // ============================================================

    // Общий размер папки в байтах (рекурсивно)
    public int getTotalSizeBytes() {
        int total = 0;
        for (MFile file : files) {
            total += file.getSizeBytes();
        }
        for (MFolder folder : subFolders) {
            total += folder.getTotalSizeBytes();
        }
        return total;
    }

    // Общее количество файлов (рекурсивно)
    public int getTotalFileCount() {
        int count = files.size();
        for (MFolder folder : subFolders) {
            count += folder.getTotalFileCount();
        }
        return count;
    }

    // ============================================================
    // NBT — сохранение и загрузка
    // ============================================================

    // Сохранить папку в NBT (рекурсивно)
    public CompoundTag toNBT() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Name",      name);
        tag.putLong("CreatedAt",   createdAt);

        // Сохраняем файлы
        ListTag filesTag = new ListTag();
        for (MFile file : files) {
            filesTag.add(file.toNBT());
        }
        tag.put("Files", filesTag);

        // Сохраняем вложенные папки рекурсивно
        ListTag foldersTag = new ListTag();
        for (MFolder folder : subFolders) {
            foldersTag.add(folder.toNBT());
        }
        tag.put("Folders", foldersTag);

        return tag;
    }

    // Загрузить папку из NBT (рекурсивно)
    public static MFolder fromNBT(CompoundTag tag) {
        MFolder folder    = new MFolder(tag.getString("Name"));
        folder.createdAt  = tag.getLong("CreatedAt");

        // Загружаем файлы
        ListTag filesTag = tag.getList("Files", Tag.TAG_COMPOUND);
        for (int i = 0; i < filesTag.size(); i++) {
            folder.addFile(MFile.fromNBT(filesTag.getCompound(i)));
        }

        // Загружаем вложенные папки рекурсивно
        ListTag foldersTag = tag.getList("Folders", Tag.TAG_COMPOUND);
        for (int i = 0; i < foldersTag.size(); i++) {
            folder.addFolder(MFolder.fromNBT(foldersTag.getCompound(i)));
        }

        return folder;
    }

    /**
     * Безопасная загрузка из NBT (для пакетов с клиента).
     * Ограничивает глубину вложенности (защита от переполнения стека),
     * чистит имена файлов/папок от запрещённых символов.
     *
     * Возвращает null, если превышена максимальная глубина.
     */
    public static MFolder fromNBTSafe(CompoundTag tag, int depth) {
        if (depth > MTCConstants.MAX_FOLDER_DEPTH) return null;

        String name = MFile.sanitizeName(tag.getString("Name"));
        if (name.isEmpty()) name = (depth == 0) ? "C:" : "folder";

        MFolder folder   = new MFolder(name);
        folder.createdAt = tag.getLong("CreatedAt");

        // Файлы — с очисткой имён и обрезкой контента
        ListTag filesTag = tag.getList("Files", Tag.TAG_COMPOUND);
        for (int i = 0; i < filesTag.size(); i++) {
            folder.addFile(MFile.fromNBTSafe(filesTag.getCompound(i)));
        }

        // Вложенные папки — рекурсивно с контролем глубины
        ListTag foldersTag = tag.getList("Folders", Tag.TAG_COMPOUND);
        for (int i = 0; i < foldersTag.size(); i++) {
            MFolder sub = MFolder.fromNBTSafe(foldersTag.getCompound(i), depth + 1);
            if (sub == null) return null; // слишком глубоко — отклоняем весь пакет
            folder.addFolder(sub);
        }

        return folder;
    }

    // ============================================================
    // ГЕТТЕРЫ И СЕТТЕРЫ
    // ============================================================

    public String        getName()       { return name; }
    public long          getCreatedAt()  { return createdAt; }
    public List<MFile>   getFiles()      { return files; }
    public List<MFolder> getSubFolders() { return subFolders; }

    public void setName(String name) { this.name = name; }
}
