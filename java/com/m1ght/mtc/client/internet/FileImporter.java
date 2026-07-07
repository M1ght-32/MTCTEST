// src/main/java/com/m1ght/mtc/client/internet/FileImporter.java

package com.m1ght.mtc.client.internet;

import com.m1ght.mtc.util.MTCConstants;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Импорт текстовых файлов с ФИЗИЧЕСКОГО компьютера игрока.
 *
 * Использует нативный диалог выбора файла (LWJGL TinyFileDialogs, входит в
 * комплект Minecraft). Диалог блокирующий, поэтому запускается в ОТДЕЛЬНОМ
 * потоке — иначе он может подвесить рендер-поток игры и не открыться.
 * Результат возвращается обратно в игровой поток через Minecraft.execute().
 */
@OnlyIn(Dist.CLIENT)
public final class FileImporter {

    private FileImporter() {}

    // Результат импорта
    public record Imported(String baseName, String extension, String content) {}

    /**
     * Открывает нативный диалог выбора файла в фоновом потоке.
     * Колбэк вызывается в игровом потоке: с результатом, либо с null при
     * отмене/ошибке.
     */
    public static void pickAndReadAsync(Consumer<Imported> onResult) {
        Thread t = new Thread(() -> {
            Imported result = pickAndReadBlocking();
            // Возвращаемся в игровой поток для безопасного изменения ФС/GUI
            Minecraft.getInstance().execute(() -> onResult.accept(result));
        }, "MTC-FileImport");
        t.setDaemon(true);
        t.start();
    }

    // Блокирующая часть — выполняется в фоновом потоке
    private static Imported pickAndReadBlocking() {
        String path;

        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer filters = stack.mallocPointer(3);
            filters.put(stack.UTF8("*.txt"));
            filters.put(stack.UTF8("*.site"));
            filters.put(stack.UTF8("*.html"));
            filters.flip();

            path = TinyFileDialogs.tinyfd_openFileDialog(
                    "Импорт файла",
                    "",
                    filters,
                    "Текстовые файлы",
                    false
            );
        } catch (Throwable e) {
            return null;
        }

        if (path == null || path.isEmpty()) return null; // отмена

        try {
            Path p = Path.of(path);
            String fileName = p.getFileName().toString();

            String base;
            String ext;
            int dot = fileName.lastIndexOf('.');
            if (dot > 0) {
                base = fileName.substring(0, dot);
                ext  = fileName.substring(dot);
            } else {
                base = fileName;
                ext  = ".txt";
            }

            String content = Files.readString(p);
            if (content.length() > MTCConstants.MAX_FILE_CONTENT_LENGTH) {
                content = content.substring(0, MTCConstants.MAX_FILE_CONTENT_LENGTH);
            }

            return new Imported(base, ext, content);
        } catch (Throwable e) {
            return null;
        }
    }
}
