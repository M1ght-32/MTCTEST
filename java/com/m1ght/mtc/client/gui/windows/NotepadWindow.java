// src/main/java/com/m1ght/mtc/client/gui/windows/NotepadWindow.java

package com.m1ght.mtc.client.gui.windows;

import com.m1ght.mtc.client.gui.MTCColors;
import com.m1ght.mtc.common.filesystem.FileSystem;
import com.m1ght.mtc.common.filesystem.MFile;
import com.m1ght.mtc.common.filesystem.MFolder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public class NotepadWindow extends BaseWindow {

    // ============================================================
    // КОНСТАНТЫ
    // ============================================================

    private static final int TEXT_PADDING  = 4;
    private static final int LINE_HEIGHT   = 10;
    private static final int SCROLLBAR_W   = 8;
    private static final int SCROLL_SPEED  = 3;
    private static final int STATUS_BAR_H  = 14;

    // Мигание курсора — тики
    private static final int CURSOR_BLINK_ON  = 20; // тиков курсор виден
    private static final int CURSOR_BLINK_OFF = 10; // тиков курсор скрыт
    private static final int CURSOR_BLINK_TOTAL = CURSOR_BLINK_ON + CURSOR_BLINK_OFF;

    // ============================================================
    // ФАЙЛОВАЯ СИСТЕМА
    // ============================================================

    private final FileSystem fileSystem;
    private MFile  currentFile       = null;
    private String currentFolderPath = FileSystem.FOLDER_DOCUMENTS;

    // ============================================================
    // КОЛЛБЭКИ
    // ============================================================

    private final Runnable              onFileSaved;
    private final SaveAsRequestCallback onSaveAsRequest;

    public interface SaveAsRequestCallback {
        void requestSaveAs(SaveAsDialog.SaveCallback callback);
    }

    // ============================================================
    // СОСТОЯНИЕ РЕДАКТОРА
    // ============================================================

    private final StringBuilder text              = new StringBuilder();
    private int                 cursorPos         = 0;
    private int                 cursorTimer       = 0;
    private boolean             hasUnsavedChanges = false;

    // Запоминаем желаемую колонку при движении вверх/вниз
    // чтобы курсор не "съезжал" на коротких строках
    private int preferredCol = 0;

    // ============================================================
    // СКРОЛЛ
    // ============================================================

    private int     scrollOffset             = 0;
    private int     cachedMaxScroll          = 0;
    private int     cachedTotalLines         = 0;
    private boolean draggingScrollbar        = false;
    private int     scrollbarDragStartY      = 0;
    private int     scrollbarDragStartOffset = 0;

    // Кешируем последние построенные строки для использования в кликах
    private List<String> cachedLines = new ArrayList<>();

    // Последний использованный font — нужен для getCursorLineCol вне рендера
    private Font cachedFont = null;

    // ============================================================
    // КОНСТРУКТОР — новый файл
    // ============================================================

    public NotepadWindow(int x, int y, int width, int height,
                         int screenW, int screenH,
                         FileSystem fileSystem,
                         Runnable onFileSaved,
                         SaveAsRequestCallback onSaveAsRequest) {
        super("Блокнот — Новый файл", x, y, width, height, screenW, screenH);
        this.fileSystem      = fileSystem;
        this.onFileSaved     = onFileSaved;
        this.onSaveAsRequest = onSaveAsRequest;
    }

    // ============================================================
    // КОНСТРУКТОР — открыть существующий файл
    // ============================================================

    public NotepadWindow(int x, int y, int width, int height,
                         int screenW, int screenH,
                         FileSystem fileSystem,
                         MFile file, String folderPath,
                         Runnable onFileSaved,
                         SaveAsRequestCallback onSaveAsRequest) {
        super("Блокнот — " + file.getFullName(),
                x, y, width, height, screenW, screenH);
        this.fileSystem        = fileSystem;
        this.currentFile       = file;
        this.currentFolderPath = folderPath;
        this.onFileSaved       = onFileSaved;
        this.onSaveAsRequest   = onSaveAsRequest;
        this.text.append(file.getContent());
        this.cursorPos = text.length();
    }

    // ============================================================
    // СОХРАНЕНИЕ СОСТОЯНИЯ (сессия через рестарт)
    // ============================================================

    @Override
    public String windowType() { return "notepad"; }

    @Override
    protected void saveState(CompoundTag tag) {
        tag.putString("Text", text.toString());
        tag.putInt("Cursor", cursorPos);
        tag.putInt("Scroll", scrollOffset);
        tag.putBoolean("Unsaved", hasUnsavedChanges);
        tag.putString("Folder", currentFolderPath);
        // Привязка к файлу — по полному имени (если файл сохранён)
        if (currentFile != null) {
            tag.putString("FileName", currentFile.getFullName());
        }
    }

    @Override
    public void loadState(CompoundTag tag) {
        text.setLength(0);
        text.append(tag.getString("Text"));
        cursorPos         = Math.min(tag.getInt("Cursor"), text.length());
        scrollOffset      = tag.getInt("Scroll");
        hasUnsavedChanges = tag.getBoolean("Unsaved");
        currentFolderPath = tag.contains("Folder")
                ? tag.getString("Folder") : FileSystem.FOLDER_DOCUMENTS;
        // Восстанавливаем привязку к файлу, если он ещё существует
        if (tag.contains("FileName")) {
            MFolder folder = fileSystem.getFolder(currentFolderPath);
            if (folder != null) {
                currentFile = folder.findFile(tag.getString("FileName"));
            }
        }
    }

    // ============================================================
    // ВСПОМОГАТЕЛЬНЫЕ — строки
    // ============================================================

    // Разбиваем текст на строки с учётом переноса
    private List<String> buildLines(Font font) {
        List<String> result = new ArrayList<>();
        int maxW = getTextAreaWidth();

        String[] paragraphs = text.toString().split("\n", -1);
        for (String paragraph : paragraphs) {
            if (paragraph.isEmpty()) {
                result.add("");
                continue;
            }

            String remaining = paragraph;
            while (!remaining.isEmpty()) {
                int cutAt = remaining.length();
                while (cutAt > 0
                        && font.width(remaining.substring(0, cutAt)) > maxW) {
                    cutAt--;
                }
                if (cutAt == 0) cutAt = 1;
                result.add(remaining.substring(0, cutAt));
                remaining = remaining.substring(cutAt);
            }
        }
        return result;
    }

    private int getTextAreaWidth() {
        return getContentWidth() - TEXT_PADDING * 2 - SCROLLBAR_W - 4;
    }

    private int getTextAreaHeight() {
        return getContentHeight() - STATUS_BAR_H - TEXT_PADDING * 2;
    }

    private int getVisibleLines() {
        return Math.max(1, getTextAreaHeight() / LINE_HEIGHT);
    }

    private void clampScroll() {
        scrollOffset = Math.max(0, Math.min(scrollOffset, cachedMaxScroll));
    }

    // Автоскролл к курсору — вызывается только при вводе/навигации клавишами
    private void autoScrollToCursor(int cursorLine) {
        int visible = getVisibleLines();
        if (cursorLine < scrollOffset) {
            scrollOffset = cursorLine;
        } else if (cursorLine >= scrollOffset + visible) {
            scrollOffset = cursorLine - visible + 1;
        }
        clampScroll();
    }

    // ============================================================
    // ПОЗИЦИЯ КУРСОРА В СТРОКАХ
    // ============================================================

    // Возвращает [строка, колонка] для заданного charIndex
    private int[] getLineColForChar(Font font, List<String> lines, int charIndex) {
        int maxW    = getTextAreaWidth();
        int idx     = 0;
        int lineIdx = 0;
        String full = text.toString();
        String[] paragraphs = full.split("\n", -1);

        for (String paragraph : paragraphs) {
            if (paragraph.isEmpty()) {
                if (charIndex == idx) return new int[]{lineIdx, 0};
                idx++;
                lineIdx++;
                continue;
            }

            String remaining = paragraph;
            while (!remaining.isEmpty()) {
                int cutAt = remaining.length();
                while (cutAt > 0
                        && font.width(remaining.substring(0, cutAt)) > maxW) {
                    cutAt--;
                }
                if (cutAt == 0) cutAt = 1;

                int lineStart = idx;
                int lineEnd   = idx + cutAt;

                if (charIndex >= lineStart && charIndex <= lineEnd) {
                    return new int[]{lineIdx, charIndex - lineStart};
                }

                idx       += cutAt;
                remaining  = remaining.substring(cutAt);
                lineIdx++;
            }
            idx++; // за \n
        }

        return new int[]{Math.max(0, lineIdx - 1), 0};
    }

    // Возвращает charIndex для начала строки lineIndex
    private int getCharIndexForLineStart(Font font, List<String> lines, int lineIndex) {
        int maxW    = getTextAreaWidth();
        int idx     = 0;
        int lineIdx = 0;
        String full = text.toString();
        String[] paragraphs = full.split("\n", -1);

        for (String paragraph : paragraphs) {
            if (lineIdx == lineIndex) return idx;

            if (paragraph.isEmpty()) {
                idx++;
                lineIdx++;
                continue;
            }

            String remaining = paragraph;
            while (!remaining.isEmpty()) {
                int cutAt = remaining.length();
                while (cutAt > 0
                        && font.width(remaining.substring(0, cutAt)) > maxW) {
                    cutAt--;
                }
                if (cutAt == 0) cutAt = 1;

                if (lineIdx == lineIndex) return idx;

                idx       += cutAt;
                remaining  = remaining.substring(cutAt);
                lineIdx++;
            }
            idx++; // за \n
        }

        return text.length();
    }

    // ============================================================
    // РЕНДЕР
    // ============================================================

    @Override
    protected void renderContent(GuiGraphics graphics, Font font,
                                 int mouseX, int mouseY) {
        cachedFont = font;

        int contentX = getContentX();
        int contentY = getContentY();
        int contentW = getContentWidth();
        int contentH = getContentHeight();

        // Белый фон
        graphics.fill(contentX, contentY,
                contentX + contentW,
                contentY + contentH,
                MTCColors.WINDOW_CONTENT_BG);

        // Рамка
        graphics.fill(contentX, contentY,
                contentX + contentW, contentY + 1,
                MTCColors.BORDER_DARK);
        graphics.fill(contentX, contentY,
                contentX + 1, contentY + contentH,
                MTCColors.BORDER_DARK);

        // Строим строки — кешируем
        cachedLines      = buildLines(font);
        cachedTotalLines = cachedLines.size();
        cachedMaxScroll  = Math.max(0, cachedTotalLines - getVisibleLines());

        // Просто зажимаем скролл — БЕЗ автоскролла к курсору
        clampScroll();

        // Позиция курсора для рендера
        int[] cursorLC   = getLineColForChar(font, cachedLines, cursorPos);
        int   cursorLine = cursorLC[0];

        // Текст
        renderText(graphics, font, cachedLines, cursorLine, cursorLC[1]);

        // Скроллбар
        renderScrollbar(graphics, mouseX, mouseY);

        // Статус
        renderStatusBar(graphics, font);
    }

    // ============================================================
    // РЕНДЕР ТЕКСТА
    // ============================================================

    private void renderText(GuiGraphics graphics, Font font,
                            List<String> lines,
                            int cursorLine, int cursorCol) {
        int startX   = getContentX() + TEXT_PADDING;
        int startY   = getContentY() + TEXT_PADDING;
        int maxLines = getVisibleLines();

        // Мигание курсора — виден в первые CURSOR_BLINK_ON тиков цикла
        boolean cursorVisible = isFocused()
                && (cursorTimer % CURSOR_BLINK_TOTAL) < CURSOR_BLINK_ON;

        for (int i = 0; i < maxLines; i++) {
            int lineIndex = i + scrollOffset;
            if (lineIndex >= lines.size()) break;

            String line = lines.get(lineIndex);
            int    lineY = startY + i * LINE_HEIGHT;

            // Текст строки
            graphics.drawString(font, line, startX, lineY,
                    MTCColors.TEXT, false);

            // Курсор
            if (cursorVisible && lineIndex == cursorLine) {
                int col     = Math.min(cursorCol, line.length());
                int cursorX = startX + font.width(line.substring(0, col));

                // Рисуем курсор как тонкую вертикальную линию
                graphics.fill(cursorX, lineY,
                        cursorX + 1, lineY + LINE_HEIGHT - 1,
                        MTCColors.TEXT);
            }
        }
    }

    // ============================================================
    // РЕНДЕР СКРОЛЛБАРА
    // ============================================================

    private void renderScrollbar(GuiGraphics graphics, int mouseX, int mouseY) {
        if (cachedTotalLines <= getVisibleLines()) return;

        int trackX = getContentX() + getContentWidth() - SCROLLBAR_W - 1;
        int trackY = getContentY() + 1;
        int trackH = getContentHeight() - STATUS_BAR_H - 2;

        // Фон трека
        graphics.fill(trackX, trackY,
                trackX + SCROLLBAR_W, trackY + trackH,
                0xFFD4D0C8);

        // Рамка трека
        graphics.fill(trackX, trackY,
                trackX + SCROLLBAR_W, trackY + 1,      MTCColors.BORDER_DARK);
        graphics.fill(trackX, trackY,
                trackX + 1, trackY + trackH,            MTCColors.BORDER_DARK);
        graphics.fill(trackX, trackY + trackH - 1,
                trackX + SCROLLBAR_W, trackY + trackH, MTCColors.BORDER_LIGHT);
        graphics.fill(trackX + SCROLLBAR_W - 1, trackY,
                trackX + SCROLLBAR_W, trackY + trackH, MTCColors.BORDER_LIGHT);

        // Ползунок
        float ratio  = (float) getVisibleLines() / cachedTotalLines;
        int   thumbH = Math.max(12, (int)(trackH * ratio));

        float scrollRatio = cachedMaxScroll > 0
                ? (float) scrollOffset / cachedMaxScroll
                : 0f;
        int thumbY = trackY + (int)((trackH - thumbH) * scrollRatio);

        boolean hovered = mouseX >= trackX
                && mouseX <= trackX + SCROLLBAR_W
                && mouseY >= thumbY
                && mouseY <= thumbY + thumbH;

        // Фон ползунка
        graphics.fill(trackX + 1, thumbY,
                trackX + SCROLLBAR_W - 1, thumbY + thumbH,
                hovered || draggingScrollbar
                        ? MTCColors.BORDER_DARK
                        : MTCColors.BUTTON_BG);

        // 3D рамка ползунка
        graphics.fill(trackX + 1, thumbY,
                trackX + SCROLLBAR_W - 1, thumbY + 1,      MTCColors.BORDER_LIGHT);
        graphics.fill(trackX + 1, thumbY,
                trackX + 2, thumbY + thumbH,                MTCColors.BORDER_LIGHT);
        graphics.fill(trackX + 1, thumbY + thumbH - 1,
                trackX + SCROLLBAR_W - 1, thumbY + thumbH, MTCColors.BORDER_DARKEST);
        graphics.fill(trackX + SCROLLBAR_W - 2, thumbY,
                trackX + SCROLLBAR_W - 1, thumbY + thumbH, MTCColors.BORDER_DARKEST);
    }

    // ============================================================
    // СТРОКА СТАТУСА
    // ============================================================

    private void renderStatusBar(GuiGraphics graphics, Font font) {
        int statusY = getContentY() + getContentHeight() - STATUS_BAR_H;
        int statusX = getContentX() + TEXT_PADDING;

        graphics.fill(getContentX(), statusY,
                getContentX() + getContentWidth(),
                getContentY() + getContentHeight(),
                MTCColors.TASKBAR_BG);

        graphics.fill(getContentX(), statusY,
                getContentX() + getContentWidth(), statusY + 1,
                MTCColors.BORDER_DARK);

        String status = hasUnsavedChanges ? "* Не сохранено" : "Сохранено";
        graphics.drawString(font, status, statusX, statusY + 3,
                MTCColors.TEXT_DISABLED, false);

        String sizeInfo = text.length() + " симв.";
        int    sizeW    = font.width(sizeInfo);
        graphics.drawString(font, sizeInfo,
                getContentX() + getContentWidth()
                        - sizeW - TEXT_PADDING - SCROLLBAR_W,
                statusY + 3,
                MTCColors.TEXT_DISABLED, false);
    }

    // ============================================================
    // TICK — мигание курсора
    // ============================================================

    public void tick() {
        cursorTimer = (cursorTimer + 1) % CURSOR_BLINK_TOTAL;
    }

    // ============================================================
    // СКРОЛЛ КОЛЁСИКОМ
    // ============================================================

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (!isOverWindow((int)mouseX, (int)mouseY)) return false;

        scrollOffset -= (int)(delta * SCROLL_SPEED);
        clampScroll();
        return true;
    }

    // ============================================================
    // КЛИК МЫШЬЮ — перемещение курсора
    // ============================================================

    @Override
    protected boolean onContentClicked(int mouseX, int mouseY, int button) {
        // Клик на скроллбар
        int trackX = getContentX() + getContentWidth() - SCROLLBAR_W - 1;
        if (mouseX >= trackX && mouseX <= trackX + SCROLLBAR_W) {
            draggingScrollbar        = true;
            scrollbarDragStartY      = mouseY;
            scrollbarDragStartOffset = scrollOffset;
            return true;
        }

        // Клик в область текста — перемещаем курсор
        int textAreaX = getContentX() + TEXT_PADDING;
        int textAreaY = getContentY() + TEXT_PADDING;
        int textAreaW = getTextAreaWidth();
        int textAreaH = getTextAreaHeight();

        if (mouseX >= textAreaX && mouseX <= textAreaX + textAreaW
                && mouseY >= textAreaY && mouseY <= textAreaY + textAreaH) {
            moveCursorToClick(mouseX, mouseY);
            return true;
        }

        return false;
    }

    // Вычисляем позицию курсора по клику мыши
    private void moveCursorToClick(int mouseX, int mouseY) {
        if (cachedFont == null || cachedLines.isEmpty()) return;

        int startX = getContentX() + TEXT_PADDING;
        int startY = getContentY() + TEXT_PADDING;

        // Определяем на какую строку кликнули
        int clickedVisualLine = (mouseY - startY) / LINE_HEIGHT;
        int clickedLineIndex  = scrollOffset + clickedVisualLine;

        // Зажимаем в допустимые пределы
        clickedLineIndex = Math.max(0,
                Math.min(clickedLineIndex, cachedLines.size() - 1));

        String line    = cachedLines.get(clickedLineIndex);
        int    relX    = mouseX - startX;

        // Ищем ближайшую позицию в строке
        int bestCol = 0;
        int bestDist = Integer.MAX_VALUE;

        for (int col = 0; col <= line.length(); col++) {
            int charX = cachedFont.width(line.substring(0, col));
            int dist  = Math.abs(charX - relX);
            if (dist < bestDist) {
                bestDist = dist;
                bestCol  = col;
            }
        }

        // Переводим (строка, колонка) → charIndex в тексте
        int charIndex = getCharIndexForLineStart(
                cachedFont, cachedLines, clickedLineIndex) + bestCol;

        // Зажимаем в длину текста
        cursorPos    = Math.max(0, Math.min(charIndex, text.length()));
        preferredCol = bestCol;

        // Сбрасываем таймер мигания чтобы курсор сразу был виден
        cursorTimer = 0;
    }

    // ============================================================
    // ПЕРЕТАСКИВАНИЕ СКРОЛЛБАРА
    // ============================================================

    @Override
    public boolean mouseDragged(double mouseX, double mouseY,
                                int button, double dragX, double dragY) {
        if (draggingScrollbar) {
            int trackH = getContentHeight() - STATUS_BAR_H - 2;
            int dy     = (int)mouseY - scrollbarDragStartY;

            if (cachedMaxScroll > 0 && trackH > 0) {
                scrollOffset = scrollbarDragStartOffset
                        + dy * cachedMaxScroll / trackH;
            }
            clampScroll();
            return true;
        }

        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingScrollbar) {
            draggingScrollbar = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    // ============================================================
    // КЛАВИШИ
    // ============================================================

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        boolean ctrl = (modifiers & 2) != 0;

        if (ctrl && keyCode == 83) {
            save();
            return true;
        }

        boolean handled = false;

        switch (keyCode) {
            case 259 -> { // Backspace
                if (cursorPos > 0) {
                    text.deleteCharAt(cursorPos - 1);
                    cursorPos--;
                    hasUnsavedChanges = true;
                }
                preferredCol = -1;
                cursorTimer  = 0;
                handled      = true;
            }
            case 261 -> { // Delete
                if (cursorPos < text.length()) {
                    text.deleteCharAt(cursorPos);
                    hasUnsavedChanges = true;
                }
                preferredCol = -1;
                handled      = true;
            }
            case 257, 335 -> { // Enter
                text.insert(cursorPos, '\n');
                cursorPos++;
                hasUnsavedChanges = true;
                preferredCol      = 0;
                cursorTimer       = 0;
                handled           = true;
            }
            case 263 -> { // Влево
                if (cursorPos > 0) cursorPos--;
                preferredCol = -1;
                cursorTimer  = 0;
                handled      = true;
            }
            case 262 -> { // Вправо
                if (cursorPos < text.length()) cursorPos++;
                preferredCol = -1;
                cursorTimer  = 0;
                handled      = true;
            }
            case 265 -> { // Вверх
                moveUp();
                handled = true;
            }
            case 264 -> { // Вниз
                moveDown();
                handled = true;
            }
            case 268 -> { // Home
                moveToLineStart();
                handled = true;
            }
            case 269 -> { // End
                moveToLineEnd();
                handled = true;
            }
            case 266 -> { // Page Up
                scrollOffset = Math.max(0, scrollOffset - getVisibleLines());
                handled      = true;
            }
            case 267 -> { // Page Down
                scrollOffset = Math.min(cachedMaxScroll,
                        scrollOffset + getVisibleLines());
                handled      = true;
            }
        }

        // Автоскролл к курсору после любой клавиши навигации
        if (handled && cachedFont != null && !cachedLines.isEmpty()) {
            int[] lc = getLineColForChar(cachedFont, cachedLines, cursorPos);
            autoScrollToCursor(lc[0]);
        }

        return handled;
    }

    // ============================================================
    // НАВИГАЦИЯ КУРСОРА
    // ============================================================

    // Стрелка вверх
    private void moveUp() {
        if (cachedFont == null || cachedLines.isEmpty()) return;

        int[] lc = getLineColForChar(cachedFont, cachedLines, cursorPos);
        int   currentLine = lc[0];
        int   currentCol  = lc[1];

        // Запоминаем желаемую колонку если не запомнена
        if (preferredCol < 0) preferredCol = currentCol;

        if (currentLine <= 0) {
            // Уже на первой строке — идём в начало
            cursorPos    = 0;
            cursorTimer  = 0;
            return;
        }

        // Идём на строку выше
        int targetLine = currentLine - 1;
        String targetLineText = cachedLines.get(targetLine);

        // Ищем позицию в targetLine максимально близкую к preferredCol
        int col = findColByPreferredX(targetLineText, preferredCol);

        cursorPos   = getCharIndexForLineStart(
                cachedFont, cachedLines, targetLine) + col;
        cursorPos   = Math.max(0, Math.min(cursorPos, text.length()));
        cursorTimer = 0;
    }

    // Стрелка вниз
    private void moveDown() {
        if (cachedFont == null || cachedLines.isEmpty()) return;

        int[] lc = getLineColForChar(cachedFont, cachedLines, cursorPos);
        int   currentLine = lc[0];
        int   currentCol  = lc[1];

        // Запоминаем желаемую колонку
        if (preferredCol < 0) preferredCol = currentCol;

        if (currentLine >= cachedLines.size() - 1) {
            // Уже на последней строке — идём в конец
            cursorPos   = text.length();
            cursorTimer = 0;
            return;
        }

        // Идём на строку ниже
        int targetLine = currentLine + 1;
        String targetLineText = cachedLines.get(targetLine);

        int col = findColByPreferredX(targetLineText, preferredCol);

        cursorPos   = getCharIndexForLineStart(
                cachedFont, cachedLines, targetLine) + col;
        cursorPos   = Math.max(0, Math.min(cursorPos, text.length()));
        cursorTimer = 0;
    }

    // Находим колонку в строке ближайшую к preferredCol (по символам, не пикселям)
    private int findColByPreferredX(String line, int preferredColChar) {
        return Math.min(preferredColChar, line.length());
    }

    private void moveToLineStart() {
        if (cachedFont == null || cachedLines.isEmpty()) return;
        int[] lc        = getLineColForChar(cachedFont, cachedLines, cursorPos);
        int   lineStart = getCharIndexForLineStart(
                cachedFont, cachedLines, lc[0]);
        cursorPos    = lineStart;
        preferredCol = 0;
        cursorTimer  = 0;
    }

    private void moveToLineEnd() {
        if (cachedFont == null || cachedLines.isEmpty()) return;
        int[] lc   = getLineColForChar(cachedFont, cachedLines, cursorPos);
        String line = cachedLines.get(lc[0]);
        cursorPos    = getCharIndexForLineStart(
                cachedFont, cachedLines, lc[0]) + line.length();
        cursorPos    = Math.min(cursorPos, text.length());
        preferredCol = line.length();
        cursorTimer  = 0;
    }

    // ============================================================
    // СОХРАНЕНИЕ
    // ============================================================

    private void save() {
        if (currentFile == null) {
            onSaveAsRequest.requestSaveAs(name -> {
                MFolder folder = fileSystem.getFolder(currentFolderPath);
                if (folder == null) return "Папка не найдена!";

                String fullName = name + MFile.Extension.TXT.ext;
                if (folder.hasFile(fullName)) {
                    return "Файл \"" + fullName + "\" уже существует!";
                }

                currentFile = fileSystem.createFile(
                        currentFolderPath, name, MFile.Extension.TXT);
                if (currentFile == null) return "Не удалось создать файл!";

                currentFile.setContent(text.toString());
                hasUnsavedChanges = false;
                onFileSaved.run();
                return null;
            });
        } else {
            currentFile.setContent(text.toString());
            hasUnsavedChanges = false;
            onFileSaved.run();
        }
    }

    // ============================================================
    // ВВОД СИМВОЛОВ
    // ============================================================

    @Override
    public boolean charTyped(char c, int modifiers) {
        text.insert(cursorPos, c);
        cursorPos++;
        hasUnsavedChanges = true;
        preferredCol      = -1;
        cursorTimer       = 0;

        // Автоскролл только при вводе
        if (cachedFont != null && !cachedLines.isEmpty()) {
            int[] lc = getLineColForChar(cachedFont, cachedLines, cursorPos);
            autoScrollToCursor(lc[0]);
        }

        return true;
    }

    // ============================================================
    // ГЕТТЕРЫ
    // ============================================================

    public String  getText()        { return text.toString(); }
    public MFile   getCurrentFile() { return currentFile; }
    public boolean hasUnsaved()     { return hasUnsavedChanges; }

    public void setText(String content) {
        text.setLength(0);
        text.append(content);
        cursorPos    = text.length();
        scrollOffset = 0;
        preferredCol = -1;
    }
}
