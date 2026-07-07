// src/main/java/com/m1ght/mtc/client/gui/windows/ExplorerWindow.java

package com.m1ght.mtc.client.gui.windows;

import com.m1ght.mtc.client.gui.MTCColors;
import com.m1ght.mtc.client.gui.MTCSizes;
import com.m1ght.mtc.client.gui.desktop.ContextMenu;
import com.m1ght.mtc.common.filesystem.FileSystem;
import net.minecraft.nbt.CompoundTag;
import com.m1ght.mtc.common.filesystem.MFile;
import com.m1ght.mtc.common.filesystem.MFolder;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@OnlyIn(Dist.CLIENT)
public class ExplorerWindow extends BaseWindow {

    // ============================================================
    // КОНСТАНТЫ
    // ============================================================

    private static final int SIDE_PANEL_W    = 110;
    private static final int ROW_H           = 16;
    private static final int TOOLBAR_H       = 22;
    private static final int STATUS_BAR_H    = 14;
    private static final int ROW_PADDING_X   = 4;
    private static final int COL_NAME_W      = 140;
    private static final int COL_SIZE_W      = 60;
    private static final int TOOLBAR_BTN_W   = 24;
    private static final int TOOLBAR_BTN_H   = 16;
    private static final int TOOLBAR_BTN_GAP = 2;
    private static final int SCROLLBAR_W     = 8;
    private static final int SCROLL_SPEED    = 3;

    // Ширина области треугольника раскрытия
    private static final int EXPAND_BTN_W    = 8;

    // ============================================================
    // ЦВЕТА
    // ============================================================

    private static final int COLOR_LIST_BG      = 0xFFFFFFFF;
    private static final int COLOR_HEADER_BG    = 0xFFD4D0C8;
    private static final int COLOR_SELECTED_ROW = 0xFF0000AA;
    private static final int COLOR_SELECTED_TXT = 0xFFFFFFFF;

    // Подсветка при drag & drop
    private static final int COLOR_DROP_HIGHLIGHT = 0x4400AA00;

    // ============================================================
    // ФАЙЛОВАЯ СИСТЕМА
    // ============================================================

    private final FileSystem fileSystem;

    // ============================================================
    // НАВИГАЦИЯ
    // ============================================================

    private String             currentPath   = "C:";
    private final List<String> history       = new ArrayList<>();
    private int                historyIndex  = -1;

    // ============================================================
    // СОСТОЯНИЕ
    // ============================================================

    private int    selectedIndex  = -1;
    private long   lastClickTime  = 0;
    private int    lastClickIndex = -1;

    private static final long DOUBLE_CLICK_MS = 400;

    private String renameBuffer = null;
    private int    renameIndex  = -1;

    // ============================================================
    // РАСКРЫТИЕ ПАПОК В ДЕРЕВЕ
    // ============================================================

    // Пути развёрнутых папок
    private final Set<String> expandedFolders = new HashSet<>();

    // ============================================================
    // СКРОЛЛ — список файлов
    // ============================================================

    private int     fileListScrollOffset             = 0;
    private int     fileListMaxScroll                = 0;
    private boolean fileListDraggingScrollbar        = false;
    private int     fileListScrollbarDragStartY      = 0;
    private int     fileListScrollbarDragStartOffset = 0;

    // ============================================================
    // СКРОЛЛ — левая панель
    // ============================================================

    private int sidePanelScrollOffset = 0;
    private int sidePanelMaxScroll    = 0;

    // ============================================================
    // DRAG & DROP — приём файлов
    // ============================================================

    // Подсвечиваем область при наведении файла
    private boolean isDropTarget = false;

    // ============================================================
    // DRAG & DROP — вытаскивание файла на рабочий стол
    // ============================================================

    // Файл-кандидат на вытаскивание (выбран ЛКМ, ждём начала перетаскивания)
    private MFile   dragOutCandidate = null;
    private int     dragOutStartX    = 0;
    private int     dragOutStartY    = 0;
    private boolean dragOutStarted   = false;

    // Минимальное смещение для начала вытаскивания
    private static final int DRAG_OUT_THRESHOLD = 4;

    // Слушатель — уведомляет DesktopScreen что файл потащили наружу
    public interface FileDragOutListener {
        void onFileDragOut(MFile file, String sourcePath);
    }

    private FileDragOutListener dragOutListener = null;

    public void setFileDragOutListener(FileDragOutListener listener) {
        this.dragOutListener = listener;
    }

    // Слушатель публикации файла как сайта (реализует DesktopScreen — у него computerPos)
    public interface PublishListener {
        void onPublishRequest(MFile file);
    }

    private PublishListener publishListener = null;

    public void setPublishListener(PublishListener listener) {
        this.publishListener = listener;
    }

    // Слушатель импорта файла с физического компьютера игрока.
    // Реализуется в DesktopScreen (он знает текущую папку через getCurrentPath()).
    private Runnable importListener = null;

    public void setImportListener(Runnable listener) {
        this.importListener = listener;
    }

    // ============================================================
    // КОНТЕКСТНОЕ МЕНЮ
    // ============================================================

    private final ContextMenu contextMenu;

    // ============================================================
    // КОЛЛБЭКИ
    // ============================================================

    private final OpenFileCallback onOpenFile;
    private final Runnable         onFileSystemChanged;

    public interface OpenFileCallback {
        void openFile(MFile file, String folderPath);
    }

    // ============================================================
    // КОНСТРУКТОР
    // ============================================================

    public ExplorerWindow(int x, int y, int width, int height,
                          int screenW, int screenH,
                          FileSystem fileSystem,
                          OpenFileCallback onOpenFile,
                          Runnable onFileSystemChanged) {
        super("Мой компьютер", x, y, width, height, screenW, screenH);
        this.fileSystem          = fileSystem;
        this.onOpenFile          = onOpenFile;
        this.onFileSystemChanged = onFileSystemChanged;
        this.contextMenu         = new ContextMenu(screenW, screenH);

        // C:\ всегда развёрнут
        expandedFolders.add("C:");
        navigateTo("C:");
    }

    // ============================================================
    // СОХРАНЕНИЕ СОСТОЯНИЯ (сессия через рестарт)
    // ============================================================

    @Override
    public String windowType() { return "explorer"; }

    @Override
    protected void saveState(CompoundTag tag) {
        tag.putString("Path", currentPath);
        tag.putInt("Scroll", fileListScrollOffset);
        // Развёрнутые папки в дереве
        StringBuilder exp = new StringBuilder();
        for (String p : expandedFolders) exp.append(p).append('\n');
        tag.putString("Expanded", exp.toString());
    }

    @Override
    public void loadState(CompoundTag tag) {
        String path = tag.getString("Path");
        if (path != null && !path.isEmpty()) {
            currentPath = path;
        }
        fileListScrollOffset = tag.getInt("Scroll");
        if (tag.contains("Expanded")) {
            for (String p : tag.getString("Expanded").split("\n")) {
                if (!p.isBlank()) expandedFolders.add(p);
            }
        }
        expandedFolders.add("C:");
    }

    // ============================================================
    // НАВИГАЦИЯ
    // ============================================================

    private void navigateTo(String path) {
        if (historyIndex < history.size() - 1) {
            history.subList(historyIndex + 1, history.size()).clear();
        }
        history.add(path);
        historyIndex         = history.size() - 1;
        currentPath          = path;
        selectedIndex        = -1;
        renameBuffer         = null;
        renameIndex          = -1;
        fileListScrollOffset = 0;

        // Раскрываем все папки на пути
        expandedFolders.add(path);
    }

    private void goBack() {
        if (historyIndex > 0) {
            historyIndex--;
            currentPath          = history.get(historyIndex);
            selectedIndex        = -1;
            fileListScrollOffset = 0;
        }
    }

    private void goForward() {
        if (historyIndex < history.size() - 1) {
            historyIndex++;
            currentPath          = history.get(historyIndex);
            selectedIndex        = -1;
            fileListScrollOffset = 0;
        }
    }

    private void goUp() {
        if (currentPath.equals("C:")) return;
        int    lastSlash = currentPath.lastIndexOf('/');
        String parent    = lastSlash == -1 ? "C:" : currentPath.substring(0, lastSlash);
        navigateTo(parent);
    }

    private boolean canGoBack()    { return historyIndex > 0; }
    private boolean canGoForward() { return historyIndex < history.size() - 1; }
    private boolean canGoUp()      { return !currentPath.equals("C:"); }

    // ============================================================
    // ДАННЫЕ ТЕКУЩЕЙ ПАПКИ
    // ============================================================

    private MFolder getCurrentFolder() {
        return fileSystem.getFolder(currentPath);
    }

    private List<FolderEntry> getCurrentEntries() {
        List<FolderEntry> entries = new ArrayList<>();
        MFolder folder = getCurrentFolder();
        if (folder == null) return entries;
        for (MFolder sub  : folder.getSubFolders()) entries.add(new FolderEntry(sub));
        for (MFile   file : folder.getFiles())      entries.add(new FolderEntry(file));
        return entries;
    }

    // ============================================================
    // КЛАСС ЭЛЕМЕНТА СПИСКА
    // ============================================================

    private static class FolderEntry {
        final MFolder folder;
        final MFile   file;

        FolderEntry(MFolder folder) { this.folder = folder; this.file = null; }
        FolderEntry(MFile   file)   { this.folder = null;   this.file = file; }

        boolean isFolder() { return folder != null; }

        String getName() {
            return isFolder() ? folder.getName() : file.getFullName();
        }

        String getSize() {
            return isFolder() ? "" : file.getSizeFormatted();
        }

        String getType() {
            if (isFolder()) return "Папка";
            return switch (file.getExtension()) {
                case TXT  -> "Текстовый файл";
                case DOC  -> "Документ";
                case BAT  -> "Пакетный файл";
                case EXE  -> "Программа";
                case SITE -> "Сайт";
                default   -> "Файл";
            };
        }
    }

    // ============================================================
    // КЛАСС ЭЛЕМЕНТА ДЕРЕВА
    // ============================================================

    private static class TreeItem {
        final String  label;
        final String  path;
        final int     depth;
        final boolean hasChildren;
        final boolean expanded;

        TreeItem(String label, String path, int depth,
                 boolean hasChildren, boolean expanded) {
            this.label       = label;
            this.path        = path;
            this.depth       = depth;
            this.hasChildren = hasChildren;
            this.expanded    = expanded;
        }
    }

    // ============================================================
    // ПОСТРОЕНИЕ ДЕРЕВА ПАПОК
    // ============================================================

    private List<TreeItem> buildTreeItems() {
        List<TreeItem> items = new ArrayList<>();

        // Корень C:\ всегда виден и всегда развёрнут
        MFolder root = fileSystem.getRoot();
        boolean rootHasChildren = root != null
                && !root.getSubFolders().isEmpty();

        items.add(new TreeItem("C:\\", "C:", 0,
                rootHasChildren, expandedFolders.contains("C:")));

        if (root != null && expandedFolders.contains("C:")) {
            for (MFolder sub : root.getSubFolders()) {
                addFolderToTree(items, sub, sub.getName(), 1);
            }
        }

        return items;
    }

    // Рекурсивно добавляем папку и её содержимое если развёрнута
    private void addFolderToTree(List<TreeItem> items, MFolder folder,
                                 String path, int depth) {
        boolean hasChildren = !folder.getSubFolders().isEmpty();
        boolean expanded    = expandedFolders.contains(path);

        items.add(new TreeItem(folder.getName(), path,
                depth, hasChildren, expanded));

        if (expanded) {
            for (MFolder sub : folder.getSubFolders()) {
                String subPath = path + "/" + sub.getName();
                addFolderToTree(items, sub, subPath, depth + 1);
            }
        }
    }

    // ============================================================
    // ВСПОМОГАТЕЛЬНЫЕ — скролл
    // ============================================================

    private int getFileListHeight() {
        return getContentHeight() - TOOLBAR_H - ROW_H - STATUS_BAR_H;
    }

    private int getFileListVisibleRows() {
        return Math.max(1, getFileListHeight() / ROW_H);
    }

    private int getSidePanelHeight() {
        return getContentHeight() - TOOLBAR_H - STATUS_BAR_H;
    }

    private int getSidePanelVisibleRows() {
        return Math.max(1, getSidePanelHeight() / ROW_H);
    }

    private void clampFileListScroll() {
        fileListScrollOffset = Math.max(0,
                Math.min(fileListScrollOffset, fileListMaxScroll));
    }

    private void clampSidePanelScroll() {
        sidePanelScrollOffset = Math.max(0,
                Math.min(sidePanelScrollOffset, sidePanelMaxScroll));
    }

    // ============================================================
    // DRAG & DROP — публичные методы
    // ============================================================

    // Вызывается из DesktopScreen когда над нами тащат файл
    public void setDropTarget(boolean isTarget) {
        this.isDropTarget = isTarget;
    }

    // Принять файл перетащенный с рабочего стола
    public boolean dropFile(MFile file, String sourcePath) {
        // Не перемещаем в ту же папку
        if (sourcePath.equals(currentPath)) return false;

        MFolder target = getCurrentFolder();
        if (target == null) return false;

        // Создаём копию в текущей папке
        MFile copy = fileSystem.createFile(
                currentPath, file.getName(), file.getExtension());

        if (copy == null) {
            // Файл с таким именем уже есть — добавляем суффикс
            String newName = file.getName() + " (копия)";
            copy = fileSystem.createFile(
                    currentPath, newName, file.getExtension());
        }

        if (copy != null) {
            copy.setContent(file.getContent());
            // Удаляем из источника
            fileSystem.deleteFile(sourcePath + "/" + file.getFullName());
            onFileSystemChanged.run();
            return true;
        }

        return false;
    }

    // ============================================================
    // РЕНДЕР
    // ============================================================

    @Override
    protected void renderContent(GuiGraphics graphics, Font font,
                                 int mouseX, int mouseY) {
        renderToolbar(graphics, font, mouseX, mouseY);
        renderColumnHeaders(graphics, font);
        renderSidePanel(graphics, font, mouseX, mouseY);
        renderFileList(graphics, font, mouseX, mouseY);
        renderStatusBar(graphics, font);

        // Подсветка drop target
        if (isDropTarget) {
            graphics.fill(
                    getContentX(), getContentY(),
                    getContentX() + getContentWidth(),
                    getContentY() + getContentHeight(),
                    COLOR_DROP_HIGHLIGHT
            );

            // Текст подсказки
            String hint = "Перетащите сюда для перемещения";
            int hw = font.width(hint);
            graphics.drawString(font, hint,
                    getContentX() + (getContentWidth() - hw) / 2,
                    getContentY() + getContentHeight() / 2,
                    0xFF00AA00, false);
        }

        // Контекстное меню — поверх всего
        if (contextMenu.isVisible()) {
            contextMenu.render(graphics, font, mouseX, mouseY);
        }
    }

    // Тулбар
    private void renderToolbar(GuiGraphics graphics, Font font,
                               int mouseX, int mouseY) {
        int toolY = getContentY();
        int toolX = getContentX();

        graphics.fill(toolX, toolY,
                toolX + getContentWidth(), toolY + TOOLBAR_H,
                MTCColors.WINDOW_BG);
        graphics.fill(toolX, toolY + TOOLBAR_H - 1,
                toolX + getContentWidth(), toolY + TOOLBAR_H,
                MTCColors.BORDER_DARK);

        int btnX = toolX + 2;
        int btnY = toolY + (TOOLBAR_H - TOOLBAR_BTN_H) / 2;

        renderToolbarButton(graphics, font, btnX, btnY, "←",
                canGoBack(),    mouseX, mouseY);
        btnX += TOOLBAR_BTN_W + TOOLBAR_BTN_GAP;

        renderToolbarButton(graphics, font, btnX, btnY, "→",
                canGoForward(), mouseX, mouseY);
        btnX += TOOLBAR_BTN_W + TOOLBAR_BTN_GAP;

        renderToolbarButton(graphics, font, btnX, btnY, "↑",
                canGoUp(),      mouseX, mouseY);
        btnX += TOOLBAR_BTN_W + TOOLBAR_BTN_GAP + 4;

        // Адресная строка
        int addrX = btnX;
        int addrW = getContentWidth() - (addrX - toolX) - 4;

        graphics.fill(addrX, btnY, addrX + addrW, btnY + TOOLBAR_BTN_H,
                0xFFFFFFFF);
        graphics.fill(addrX, btnY, addrX + addrW, btnY + 1,
                MTCColors.BORDER_DARK);
        graphics.fill(addrX, btnY, addrX + 1, btnY + TOOLBAR_BTN_H,
                MTCColors.BORDER_DARK);

        String pathText = currentPath.equals("C:")
                ? "C:\\"
                : "C:\\" + currentPath.replace("C:", "")
                .replace("/", "\\");
        // Обрезаем слева с многоточием, чтобы длинный путь не вылезал за поле
        int maxPathW = addrW - 6;
        if (font.width(pathText) > maxPathW) {
            while (pathText.length() > 1 && font.width("..." + pathText) > maxPathW) {
                pathText = pathText.substring(1);
            }
            pathText = "..." + pathText;
        }
        graphics.drawString(font, pathText,
                addrX + 3, btnY + (TOOLBAR_BTN_H - 8) / 2,
                0xFF000000, false);
    }

    private void renderToolbarButton(GuiGraphics graphics, Font font,
                                     int bx, int by, String label,
                                     boolean enabled,
                                     int mouseX, int mouseY) {
        boolean hovered = enabled
                && mouseX >= bx && mouseX <= bx + TOOLBAR_BTN_W
                && mouseY >= by && mouseY <= by + TOOLBAR_BTN_H;

        graphics.fill(bx, by, bx + TOOLBAR_BTN_W, by + TOOLBAR_BTN_H,
                hovered ? MTCColors.BUTTON_PRESSED_BG : MTCColors.BUTTON_BG);

        graphics.fill(bx, by, bx + TOOLBAR_BTN_W, by + 1,
                MTCColors.BORDER_LIGHT);
        graphics.fill(bx, by, bx + 1, by + TOOLBAR_BTN_H,
                MTCColors.BORDER_LIGHT);
        graphics.fill(bx, by + TOOLBAR_BTN_H - 1,
                bx + TOOLBAR_BTN_W, by + TOOLBAR_BTN_H,
                MTCColors.BORDER_DARKEST);
        graphics.fill(bx + TOOLBAR_BTN_W - 1, by,
                bx + TOOLBAR_BTN_W, by + TOOLBAR_BTN_H,
                MTCColors.BORDER_DARKEST);

        int tw = font.width(label);
        graphics.drawString(font, label,
                bx + (TOOLBAR_BTN_W - tw) / 2,
                by + (TOOLBAR_BTN_H - 8) / 2,
                enabled ? MTCColors.TEXT : MTCColors.TEXT_DISABLED,
                false);
    }

    // Заголовки колонок
    private void renderColumnHeaders(GuiGraphics graphics, Font font) {
        int headerY = getContentY() + TOOLBAR_H;
        int headerX = getContentX() + SIDE_PANEL_W + 1;
        int headerW = getContentWidth() - SIDE_PANEL_W - 1 - SCROLLBAR_W;

        graphics.fill(headerX, headerY,
                headerX + headerW, headerY + ROW_H, COLOR_HEADER_BG);
        graphics.fill(headerX, headerY,
                headerX + headerW, headerY + 1,     MTCColors.BORDER_LIGHT);
        graphics.fill(headerX, headerY + ROW_H - 1,
                headerX + headerW, headerY + ROW_H, MTCColors.BORDER_DARK);

        int tx = headerX + ROW_PADDING_X;
        graphics.drawString(font, "Имя",
                tx, headerY + 4, 0xFF000000, false);

        tx += COL_NAME_W;
        graphics.fill(tx, headerY, tx + 1, headerY + ROW_H,
                MTCColors.BORDER_DARK);
        graphics.drawString(font, "Размер",
                tx + ROW_PADDING_X, headerY + 4, 0xFF000000, false);

        tx += COL_SIZE_W;
        graphics.fill(tx, headerY, tx + 1, headerY + ROW_H,
                MTCColors.BORDER_DARK);
        graphics.drawString(font, "Тип",
                tx + ROW_PADDING_X, headerY + 4, 0xFF000000, false);
    }

    // Левая панель — дерево папок
    private void renderSidePanel(GuiGraphics graphics, Font font,
                                 int mouseX, int mouseY) {
        int panelX = getContentX();
        int panelY = getContentY() + TOOLBAR_H;
        int panelH = getSidePanelHeight();

        graphics.fill(panelX, panelY,
                panelX + SIDE_PANEL_W, panelY + panelH,
                COLOR_LIST_BG);
        graphics.fill(panelX + SIDE_PANEL_W, panelY,
                panelX + SIDE_PANEL_W + 1, panelY + panelH,
                MTCColors.BORDER_DARK);

        List<TreeItem> treeItems   = buildTreeItems();
        int            totalRows   = treeItems.size();
        sidePanelMaxScroll = Math.max(0,
                totalRows - getSidePanelVisibleRows());
        clampSidePanelScroll();

        int visibleRows = getSidePanelVisibleRows();
        for (int i = 0; i < visibleRows; i++) {
            int treeIndex = i + sidePanelScrollOffset;
            if (treeIndex >= treeItems.size()) break;

            TreeItem item  = treeItems.get(treeIndex);
            int      itemY = panelY + i * ROW_H;

            renderTreeItem(graphics, font, item,
                    itemY, panelX, mouseX, mouseY);
        }
    }

    // Один элемент дерева папок
    private void renderTreeItem(GuiGraphics graphics, Font font,
                                TreeItem item, int itemY,
                                int panelX, int mouseX, int mouseY) {
        boolean isCurrent = currentPath.equals(item.path);

        // Фон выделенной папки
        if (isCurrent) {
            graphics.fill(panelX + 1, itemY,
                    panelX + SIDE_PANEL_W - 1, itemY + ROW_H,
                    COLOR_SELECTED_ROW);
        }

        // Ограничиваем отступ по глубине, чтобы иконка/текст не вылезали за панель
        int maxDepth = Math.max(0, (SIDE_PANEL_W - 40) / 10);
        int depth    = Math.min(item.depth, maxDepth);
        int indentX  = panelX + 2 + depth * 10;
        int triX     = indentX;
        int triY     = itemY + ROW_H / 2;

        // Треугольник раскрытия — только если есть подпапки
        if (item.hasChildren) {
            if (item.expanded) {
                // ▼ развёрнуто
                int c = isCurrent ? 0xFFFFFFFF : 0xFF404040;
                graphics.fill(triX,     triY - 2, triX + 5, triY - 1, c);
                graphics.fill(triX + 1, triY - 1, triX + 4, triY,     c);
                graphics.fill(triX + 2, triY,     triX + 3, triY + 1, c);
            } else {
                // ▶ свёрнуто
                int c = isCurrent ? 0xFFFFFFFF : 0xFF404040;
                graphics.fill(triX,     triY - 3, triX + 1, triY + 3, c);
                graphics.fill(triX + 1, triY - 2, triX + 2, triY + 2, c);
                graphics.fill(triX + 2, triY - 1, triX + 3, triY + 1, c);
                graphics.fill(triX + 3, triY,     triX + 4, triY + 1, c);
            }
        }

        // Иконка папки
        int iconX = indentX + EXPAND_BTN_W;
        graphics.fill(iconX, itemY + 3,
                iconX + 10, itemY + 11,
                isCurrent ? 0xFFFFDD44 : 0xFFFFCC00);

        // Текст — обрезаем если не влезает (с многоточием); если места нет — скрываем
        int maxTextW = SIDE_PANEL_W - (iconX + 12 - panelX) - 4;
        if (maxTextW > 6) {
            String displayLabel = item.label;
            if (font.width(displayLabel) > maxTextW) {
                while (displayLabel.length() > 1
                        && font.width(displayLabel + "…") > maxTextW) {
                    displayLabel = displayLabel.substring(0, displayLabel.length() - 1);
                }
                displayLabel = displayLabel + "…";
            }
            graphics.drawString(font, displayLabel,
                    iconX + 12, itemY + (ROW_H - 8) / 2,
                    isCurrent ? COLOR_SELECTED_TXT : 0xFF000000,
                    false);
        }
    }

    // Список файлов — правая панель
    private void renderFileList(GuiGraphics graphics, Font font,
                                int mouseX, int mouseY) {
        int listX = getContentX() + SIDE_PANEL_W + 1;
        int listY = getContentY() + TOOLBAR_H + ROW_H;
        int listW = getContentWidth() - SIDE_PANEL_W - 1 - SCROLLBAR_W;
        int listH = getFileListHeight();

        graphics.fill(listX, listY,
                listX + listW, listY + listH, COLOR_LIST_BG);

        List<FolderEntry> entries = getCurrentEntries();

        fileListMaxScroll = Math.max(0,
                entries.size() - getFileListVisibleRows());
        clampFileListScroll();

        int visibleRows = getFileListVisibleRows();
        for (int i = 0; i < visibleRows; i++) {
            int entryIndex = i + fileListScrollOffset;
            if (entryIndex >= entries.size()) break;

            FolderEntry entry    = entries.get(entryIndex);
            boolean     selected = entryIndex == selectedIndex;
            int         rowY     = listY + i * ROW_H;

            boolean hovered = !selected
                    && mouseX >= listX && mouseX <= listX + listW
                    && mouseY >= rowY  && mouseY <= rowY + ROW_H;

            // Фон строки
            if (selected) {
                graphics.fill(listX, rowY,
                        listX + listW, rowY + ROW_H,
                        COLOR_SELECTED_ROW);
            } else if (hovered) {
                graphics.fill(listX, rowY,
                        listX + listW, rowY + ROW_H,
                        0x220000AA);
            }

            int textColor = selected ? COLOR_SELECTED_TXT : 0xFF000000;

            // Иконка элемента
            if (entry.isFolder()) {
                graphics.fill(listX + 2, rowY + 3,
                        listX + 12, rowY + 11, 0xFFFFCC00);
            } else {
                graphics.fill(listX + 2, rowY + 3,
                        listX + 12, rowY + 11, 0xFFFFFFFF);
                graphics.fill(listX + 3, rowY + 5,
                        listX + 11, rowY + 6,  0xFFAAAAAA);
                graphics.fill(listX + 3, rowY + 7,
                        listX + 11, rowY + 8,  0xFFAAAAAA);
            }

            // Имя — поле ввода при переименовании
            if (entryIndex == renameIndex && renameBuffer != null) {
                int fieldX = listX + 14;
                int fieldW = COL_NAME_W - 16;
                int fieldY = rowY + 1;
                int fieldH = ROW_H - 2;

                graphics.fill(fieldX, fieldY,
                        fieldX + fieldW, fieldY + fieldH, 0xFFFFFFFF);
                graphics.fill(fieldX, fieldY,
                        fieldX + fieldW, fieldY + 1, MTCColors.BORDER_DARK);
                graphics.fill(fieldX, fieldY,
                        fieldX + 1, fieldY + fieldH, MTCColors.BORDER_DARK);

                graphics.drawString(font, renameBuffer,
                        fieldX + 2, rowY + (ROW_H - 8) / 2,
                        0xFF000000, false);

                // Курсор
                graphics.fill(
                        fieldX + 2 + font.width(renameBuffer), rowY + 2,
                        fieldX + 3 + font.width(renameBuffer), rowY + ROW_H - 2,
                        0xFF000000);
            } else {
                String name = entry.getName();
                while (font.width(name) > COL_NAME_W - 16
                        && name.length() > 3) {
                    name = name.substring(0, name.length() - 4) + "...";
                }
                graphics.drawString(font, name,
                        listX + 14, rowY + (ROW_H - 8) / 2,
                        textColor, false);
            }

            // Размер
            graphics.drawString(font, entry.getSize(),
                    listX + COL_NAME_W + ROW_PADDING_X,
                    rowY + (ROW_H - 8) / 2,
                    textColor, false);

            // Тип
            graphics.drawString(font, entry.getType(),
                    listX + COL_NAME_W + COL_SIZE_W + ROW_PADDING_X,
                    rowY + (ROW_H - 8) / 2,
                    textColor, false);

            // Разделитель строки
            graphics.fill(listX, rowY + ROW_H - 1,
                    listX + listW, rowY + ROW_H, 0xFFE8E8E8);
        }

        // Скроллбар
        renderFileListScrollbar(graphics, mouseX, mouseY,
                listY, listH, entries.size());
    }

    // Скроллбар списка файлов
    private void renderFileListScrollbar(GuiGraphics graphics,
                                         int mouseX, int mouseY,
                                         int listY, int listH,
                                         int totalEntries) {
        int visibleRows = getFileListVisibleRows();
        if (totalEntries <= visibleRows) return;

        int trackX = getContentX() + getContentWidth() - SCROLLBAR_W - 1;
        int trackY = listY;
        int trackH = listH;

        graphics.fill(trackX, trackY,
                trackX + SCROLLBAR_W, trackY + trackH, 0xFFD4D0C8);

        graphics.fill(trackX, trackY,
                trackX + SCROLLBAR_W, trackY + 1,      MTCColors.BORDER_DARK);
        graphics.fill(trackX, trackY,
                trackX + 1, trackY + trackH,            MTCColors.BORDER_DARK);
        graphics.fill(trackX, trackY + trackH - 1,
                trackX + SCROLLBAR_W, trackY + trackH, MTCColors.BORDER_LIGHT);
        graphics.fill(trackX + SCROLLBAR_W - 1, trackY,
                trackX + SCROLLBAR_W, trackY + trackH, MTCColors.BORDER_LIGHT);

        float ratio  = (float) visibleRows / totalEntries;
        int   thumbH = Math.max(12, (int)(trackH * ratio));

        float scrollRatio = fileListMaxScroll > 0
                ? (float) fileListScrollOffset / fileListMaxScroll
                : 0f;
        int thumbY = trackY + (int)((trackH - thumbH) * scrollRatio);

        boolean hovered = mouseX >= trackX
                && mouseX <= trackX + SCROLLBAR_W
                && mouseY >= thumbY
                && mouseY <= thumbY + thumbH;

        graphics.fill(trackX + 1, thumbY,
                trackX + SCROLLBAR_W - 1, thumbY + thumbH,
                hovered || fileListDraggingScrollbar
                        ? MTCColors.BORDER_DARK
                        : MTCColors.BUTTON_BG);

        graphics.fill(trackX + 1, thumbY,
                trackX + SCROLLBAR_W - 1, thumbY + 1,      MTCColors.BORDER_LIGHT);
        graphics.fill(trackX + 1, thumbY,
                trackX + 2, thumbY + thumbH,                MTCColors.BORDER_LIGHT);
        graphics.fill(trackX + 1, thumbY + thumbH - 1,
                trackX + SCROLLBAR_W - 1, thumbY + thumbH, MTCColors.BORDER_DARKEST);
        graphics.fill(trackX + SCROLLBAR_W - 2, thumbY,
                trackX + SCROLLBAR_W - 1, thumbY + thumbH, MTCColors.BORDER_DARKEST);
    }

    // Строка статуса
    private void renderStatusBar(GuiGraphics graphics, Font font) {
        int statusY = getContentY() + getContentHeight() - STATUS_BAR_H;
        int statusX = getContentX();

        graphics.fill(statusX, statusY,
                statusX + getContentWidth(),
                statusY + STATUS_BAR_H,
                MTCColors.WINDOW_BG);
        graphics.fill(statusX, statusY,
                statusX + getContentWidth(), statusY + 1,
                MTCColors.BORDER_DARK);

        List<FolderEntry> entries = getCurrentEntries();
        String status = entries.size() + " объект"
                + (entries.size() == 1 ? ""
                : entries.size() < 5 ? "а" : "ов");

        if (selectedIndex >= 0 && selectedIndex < entries.size()) {
            FolderEntry sel = entries.get(selectedIndex);
            status = "Выбрано: " + sel.getName()
                    + (sel.isFolder() ? "" : "  " + sel.getSize());
        }

        graphics.drawString(font, status,
                statusX + 4,
                statusY + (STATUS_BAR_H - 8) / 2,
                MTCColors.TEXT, false);
    }

    // ============================================================
    // СКРОЛЛ КОЛЁСИКОМ
    // ============================================================

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (!isOverWindow((int)mouseX, (int)mouseY)) return false;

        int mx = (int) mouseX;
        int my = (int) mouseY;

        if (isOverSidePanel(mx, my)) {
            sidePanelScrollOffset -= (int)(delta * SCROLL_SPEED);
            clampSidePanelScroll();
            return true;
        }

        if (isOverFileList(mx, my)) {
            fileListScrollOffset -= (int)(delta * SCROLL_SPEED);
            clampFileListScroll();
            return true;
        }

        return false;
    }

    // ============================================================
    // ОБРАБОТКА МЫШИ
    // ============================================================

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int mx = (int) mouseX;
        int my = (int) mouseY;

        if (contextMenu.isVisible()) {
            contextMenu.mouseClicked(mouseX, mouseY, button);
            return true;
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected boolean onContentClicked(int mouseX, int mouseY, int button) {
        // Если идёт переименование — любой клик подтверждает его (кроме продолжения
        // ввода в ту же строку, что обрабатывается ниже в handleFileListClick)
        if (renameIndex >= 0) {
            confirmRename();
        }

        // Скроллбар
        int scrollbarX = getContentX() + getContentWidth() - SCROLLBAR_W - 1;
        int listY      = getContentY() + TOOLBAR_H + ROW_H;
        int listH      = getFileListHeight();

        if (mouseX >= scrollbarX && mouseX <= scrollbarX + SCROLLBAR_W
                && mouseY >= listY && mouseY <= listY + listH) {
            fileListDraggingScrollbar        = true;
            fileListScrollbarDragStartY      = mouseY;
            fileListScrollbarDragStartOffset = fileListScrollOffset;
            return true;
        }

        // Тулбар
        if (isOverToolbar(mouseX, mouseY)) {
            handleToolbarClick(mouseX, mouseY);
            return true;
        }

        // Левая панель
        if (isOverSidePanel(mouseX, mouseY)) {
            handleSidePanelClick(mouseX, mouseY, button);
            return true;
        }

        // Список файлов
        if (isOverFileList(mouseX, mouseY)) {
            handleFileListClick(mouseX, mouseY, button);
            return true;
        }

        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY,
                                int button, double dragX, double dragY) {
        if (fileListDraggingScrollbar) {
            int trackH = getFileListHeight();
            int dy     = (int)mouseY - fileListScrollbarDragStartY;

            if (fileListMaxScroll > 0 && trackH > 0) {
                fileListScrollOffset = fileListScrollbarDragStartOffset
                        + dy * fileListMaxScroll / trackH;
            }
            clampFileListScroll();
            return true;
        }

        // Вытаскивание файла на рабочий стол
        if (button == 0 && dragOutCandidate != null && !dragOutStarted) {
            int ddx = Math.abs((int) mouseX - dragOutStartX);
            int ddy = Math.abs((int) mouseY - dragOutStartY);
            if (ddx > DRAG_OUT_THRESHOLD || ddy > DRAG_OUT_THRESHOLD) {
                dragOutStarted = true;
                if (dragOutListener != null) {
                    dragOutListener.onFileDragOut(dragOutCandidate, currentPath);
                }
            }
        }

        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (fileListDraggingScrollbar) {
            fileListDraggingScrollbar = false;
            return true;
        }

        // Сбрасываем кандидата на вытаскивание
        // (само перемещение завершает DesktopScreen)
        dragOutCandidate = null;
        dragOutStarted   = false;

        return super.mouseReleased(mouseX, mouseY, button);
    }

    // ============================================================
    // КЛИКИ НА ЭЛЕМЕНТЫ
    // ============================================================

    private void handleToolbarClick(int mouseX, int mouseY) {
        int toolY = getContentY();
        int btnY  = toolY + (TOOLBAR_H - TOOLBAR_BTN_H) / 2;
        int btnX  = getContentX() + 2;

        if (mouseX >= btnX && mouseX <= btnX + TOOLBAR_BTN_W
                && mouseY >= btnY && mouseY <= btnY + TOOLBAR_BTN_H) {
            if (canGoBack()) goBack();
            return;
        }
        btnX += TOOLBAR_BTN_W + TOOLBAR_BTN_GAP;

        if (mouseX >= btnX && mouseX <= btnX + TOOLBAR_BTN_W
                && mouseY >= btnY && mouseY <= btnY + TOOLBAR_BTN_H) {
            if (canGoForward()) goForward();
            return;
        }
        btnX += TOOLBAR_BTN_W + TOOLBAR_BTN_GAP;

        if (mouseX >= btnX && mouseX <= btnX + TOOLBAR_BTN_W
                && mouseY >= btnY && mouseY <= btnY + TOOLBAR_BTN_H) {
            if (canGoUp()) goUp();
        }
    }

    private void handleSidePanelClick(int mouseX, int mouseY, int button) {
        int panelY = getContentY() + TOOLBAR_H;
        int panelX = getContentX();

        List<TreeItem> treeItems   = buildTreeItems();
        int            visibleRows = getSidePanelVisibleRows();

        for (int i = 0; i < visibleRows; i++) {
            int treeIndex = i + sidePanelScrollOffset;
            if (treeIndex >= treeItems.size()) break;

            int      itemY = panelY + i * ROW_H;
            TreeItem item  = treeItems.get(treeIndex);

            if (mouseY < itemY || mouseY > itemY + ROW_H) continue;

            // Клик на треугольник — переключаем раскрытие
            int triX = panelX + 2 + item.depth * 10;
            if (item.hasChildren
                    && mouseX >= triX
                    && mouseX <= triX + EXPAND_BTN_W) {
                if (expandedFolders.contains(item.path)) {
                    expandedFolders.remove(item.path);
                } else {
                    expandedFolders.add(item.path);
                }
                return;
            }

            // Клик на папку — переходим
            expandedFolders.add(item.path);
            navigateTo(item.path);
            return;
        }
    }

    private void handleFileListClick(int mouseX, int mouseY, int button) {
        int listY = getContentY() + TOOLBAR_H + ROW_H;

        List<FolderEntry> entries = getCurrentEntries();

        int visualRow  = (mouseY - listY) / ROW_H;
        int entryIndex = visualRow + fileListScrollOffset;

        if (entryIndex < 0 || entryIndex >= entries.size()) {
            selectedIndex = -1;
            if (button == 1) showEmptyAreaContextMenu(mouseX, mouseY);
            return;
        }

        FolderEntry entry = entries.get(entryIndex);

        if (button == 1) {
            selectedIndex = entryIndex;
            showEntryContextMenu(mouseX, mouseY, entry, entryIndex);
            return;
        }

        long now = System.currentTimeMillis();

        if (entryIndex == lastClickIndex
                && now - lastClickTime < DOUBLE_CLICK_MS) {
            onEntryDoubleClick(entry);
            lastClickTime  = 0;
            lastClickIndex = -1;
        } else {
            selectedIndex  = entryIndex;
            lastClickTime  = now;
            lastClickIndex = entryIndex;

            // Запоминаем файл как кандидата на вытаскивание на рабочий стол
            if (!entry.isFolder()) {
                dragOutCandidate = entry.file;
                dragOutStartX    = mouseX;
                dragOutStartY    = mouseY;
                dragOutStarted   = false;
            }
        }
    }

    private void onEntryDoubleClick(FolderEntry entry) {
        if (entry.isFolder()) {
            String newPath = currentPath.equals("C:")
                    ? entry.folder.getName()
                    : currentPath + "/" + entry.folder.getName();
            navigateTo(newPath);
        } else if (entry.file.getExtension() == MFile.Extension.TXT
                || entry.file.getExtension() == MFile.Extension.SITE) {
            // И текст, и сайт редактируются в блокноте
            onOpenFile.openFile(entry.file, currentPath);
        }
    }

    // ============================================================
    // КОНТЕКСТНЫЕ МЕНЮ
    // ============================================================

    private void showEntryContextMenu(int mouseX, int mouseY,
                                      FolderEntry entry, int index) {
        contextMenu.clear();
        if (entry.isFolder()) {
            contextMenu
                    .addItem("Открыть", () -> onEntryDoubleClick(entry))
                    .addSeparator()
                    .addItem("Переименовать", () -> startRename(index))
                    .addItem("Удалить",       () -> deleteEntry(entry));
        } else {
            // Публиковать можно только .site файлы
            boolean canPublish = publishListener != null
                    && entry.file.getExtension() == MFile.Extension.SITE;
            contextMenu
                    .addItem("Открыть", () -> onEntryDoubleClick(entry))
                    .addSeparator()
                    .addItem("Опубликовать как сайт",
                            () -> {
                                if (publishListener != null) {
                                    publishListener.onPublishRequest(entry.file);
                                }
                            },
                            canPublish)
                    .addSeparator()
                    .addItem("Копировать", () -> copyEntry(entry))
                    .addItem("Вырезать",   () -> cutEntry(entry))
                    .addSeparator()
                    .addItem("Переименовать", () -> startRename(index))
                    .addItem("Удалить",       () -> deleteEntry(entry));
        }
        contextMenu.show(mouseX, mouseY);
    }

    private void showEmptyAreaContextMenu(int mouseX, int mouseY) {
        contextMenu.clear()
                .addItem("Создать папку",
                        () -> createNewFolder())
                .addItem("Создать текстовый файл",
                        () -> createNewTextFile())
                .addItem("Создать сайт (.site)",
                        () -> createNewSite())
                .addSeparator()
                .addItem("Импорт с компьютера...",
                        () -> { if (importListener != null) importListener.run(); })
                .addSeparator()
                .addItem("Вставить",
                        () -> pasteEntry(), clipboard != null)
                .addSeparator()
                .addItem("Обновить", () -> selectedIndex = -1);
        contextMenu.show(mouseX, mouseY);
    }

    // ============================================================
    // ДЕЙСТВИЯ С ФАЙЛАМИ
    // ============================================================

    private FolderEntry clipboard    = null;
    private String      clipboardSrc = null;
    private boolean     isCut        = false;

    private void copyEntry(FolderEntry entry) {
        clipboard    = entry;
        clipboardSrc = currentPath;
        isCut        = false;
    }

    private void cutEntry(FolderEntry entry) {
        clipboard    = entry;
        clipboardSrc = currentPath;
        isCut        = true;
    }

    private void pasteEntry() {
        if (clipboard == null || clipboard.isFolder()) return;

        MFile src = clipboard.file;

        if (clipboardSrc.equals(currentPath) && !isCut) {
            MFile copy = fileSystem.createFile(
                    currentPath, src.getName() + " (копия)",
                    src.getExtension());
            if (copy != null) copy.setContent(src.getContent());
        } else {
            MFile copy = fileSystem.createFile(
                    currentPath, src.getName(), src.getExtension());
            if (copy != null) {
                copy.setContent(src.getContent());
                if (isCut) {
                    fileSystem.deleteFile(
                            clipboardSrc + "/" + src.getFullName());
                    clipboard = null;
                    isCut     = false;
                }
            }
        }
        onFileSystemChanged.run();
    }

    private void deleteEntry(FolderEntry entry) {
        if (entry.isFolder()) {
            String path = currentPath.equals("C:")
                    ? entry.folder.getName()
                    : currentPath + "/" + entry.folder.getName();
            fileSystem.deleteFolder(path);
        } else {
            fileSystem.deleteFile(
                    currentPath + "/" + entry.file.getFullName());
        }
        selectedIndex = -1;
        onFileSystemChanged.run();
    }

    private void startRename(int index) {
        renameIndex = index;
        List<FolderEntry> entries = getCurrentEntries();
        if (index < entries.size()) {
            FolderEntry entry = entries.get(index);
            renameBuffer = entry.isFolder()
                    ? entry.folder.getName()
                    : entry.file.getName();
        }
    }

    private void createNewFolder() {
        String  name  = "Новая папка";
        int     count = 1;
        MFolder cur   = getCurrentFolder();
        if (cur == null) return;

        while (cur.hasFolder(name)) {
            name = "Новая папка " + count++;
        }
        fileSystem.createFolder(currentPath, name);
        onFileSystemChanged.run();
    }

    private void createNewTextFile() {
        String  name  = "Новый файл";
        int     count = 1;
        MFolder cur   = getCurrentFolder();
        if (cur == null) return;

        while (cur.hasFile(name + MFile.Extension.TXT.ext)) {
            name = "Новый файл " + count++;
        }
        fileSystem.createFile(currentPath, name, MFile.Extension.TXT);
        onFileSystemChanged.run();
    }

    /**
     * Создаёт файл в ТЕКУЩЕЙ папке проводника из импортированных данных
     * (с физического компьютера игрока). Подбирает уникальное имя.
     * Возвращает true при успехе.
     */
    public boolean importFileContent(String baseName, MFile.Extension ext,
                                     String content) {
        MFolder cur = getCurrentFolder();
        if (cur == null) return false;

        // Чистим имя и подбираем уникальное
        String clean = MFile.sanitizeName(baseName);
        if (clean.isEmpty()) clean = "imported";

        String name  = clean;
        int    count = 1;
        while (cur.hasFile(name + ext.ext)) {
            name = clean + " (" + count++ + ")";
        }

        MFile file = fileSystem.createFile(currentPath, name, ext);
        if (file == null) return false;
        file.setContent(content);
        onFileSystemChanged.run();
        return true;
    }

    private void createNewSite() {
        String  name  = "Новый сайт";
        int     count = 1;
        MFolder cur   = getCurrentFolder();
        if (cur == null) return;

        while (cur.hasFile(name + MFile.Extension.SITE.ext)) {
            name = "Новый сайт " + count++;
        }
        // Заготовка с примером разметки, чтобы было понятно с чего начать
        MFile site = fileSystem.createFile(currentPath, name, MFile.Extension.SITE);
        if (site != null) {
            site.setContent(
                    "<h1>Заголовок</h1>\n"
                            + "<p>Это мой новый сайт.</p>\n"
                            + "<p>Ссылка на <a href=\"search.mtc\">поиск</a>.</p>");
        }
        onFileSystemChanged.run();
    }

    // ============================================================
    // КЛАВИШИ
    // ============================================================

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (renameIndex >= 0) return handleRenameInput(keyCode);

        switch (keyCode) {
            case 261 -> { // Delete
                if (selectedIndex >= 0) {
                    List<FolderEntry> e = getCurrentEntries();
                    if (selectedIndex < e.size()) deleteEntry(e.get(selectedIndex));
                }
                return true;
            }
            case 291 -> { // F2
                if (selectedIndex >= 0) startRename(selectedIndex);
                return true;
            }
            case 259 -> { // Backspace
                if (canGoBack()) goBack();
                return true;
            }
            case 257 -> { // Enter
                if (selectedIndex >= 0) {
                    List<FolderEntry> e = getCurrentEntries();
                    if (selectedIndex < e.size()) {
                        onEntryDoubleClick(e.get(selectedIndex));
                    }
                }
                return true;
            }
            case 264 -> { // Вниз
                List<FolderEntry> e = getCurrentEntries();
                if (selectedIndex < e.size() - 1) {
                    selectedIndex++;
                    if (selectedIndex >= fileListScrollOffset
                            + getFileListVisibleRows()) {
                        fileListScrollOffset++;
                        clampFileListScroll();
                    }
                }
                return true;
            }
            case 265 -> { // Вверх
                if (selectedIndex > 0) {
                    selectedIndex--;
                    if (selectedIndex < fileListScrollOffset) {
                        fileListScrollOffset--;
                        clampFileListScroll();
                    }
                }
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        if (renameIndex >= 0 && renameBuffer != null) {
            renameBuffer += c;
            return true;
        }
        return false;
    }

    private boolean handleRenameInput(int keyCode) {
        switch (keyCode) {
            case 257, 335 -> { confirmRename(); return true; }
            case 256      -> { renameBuffer = null; renameIndex = -1; return true; }
            case 259      -> {
                if (renameBuffer != null && !renameBuffer.isEmpty()) {
                    renameBuffer = renameBuffer
                            .substring(0, renameBuffer.length() - 1);
                }
                return true;
            }
        }
        return false;
    }

    private void confirmRename() {
        if (renameBuffer == null || renameBuffer.trim().isEmpty()) {
            renameBuffer = null;
            renameIndex  = -1;
            return;
        }

        List<FolderEntry> entries = getCurrentEntries();
        if (renameIndex >= entries.size()) {
            renameBuffer = null;
            renameIndex  = -1;
            return;
        }

        FolderEntry entry   = entries.get(renameIndex);
        String      newName = renameBuffer.trim();

        // Отклоняем недопустимые имена (символы / \ : * ? ломают пути в ФС)
        if (!MFile.isValidName(newName)) {
            renameBuffer = null;
            renameIndex  = -1;
            return;
        }

        if (entry.isFolder()) {
            MFolder folder = getCurrentFolder();
            if (folder != null && !folder.hasFolder(newName)) {
                entry.folder.setName(newName);
            }
        } else {
            MFolder folder = getCurrentFolder();
            if (folder != null
                    && !folder.hasFile(newName + entry.file.getExtension().ext)) {
                entry.file.setName(newName);
            }
        }

        renameBuffer = null;
        renameIndex  = -1;
        onFileSystemChanged.run();
    }

    // ============================================================
    // ПРОВЕРКИ ПОПАДАНИЯ
    // ============================================================

    private boolean isOverToolbar(int mx, int my) {
        return mx >= getContentX()
                && mx <= getContentX() + getContentWidth()
                && my >= getContentY()
                && my <= getContentY() + TOOLBAR_H;
    }

    private boolean isOverSidePanel(int mx, int my) {
        return mx >= getContentX()
                && mx <= getContentX() + SIDE_PANEL_W
                && my >= getContentY() + TOOLBAR_H
                && my <= getContentY() + getContentHeight() - STATUS_BAR_H;
    }

    private boolean isOverFileList(int mx, int my) {
        return mx >= getContentX() + SIDE_PANEL_W + 1
                && mx <= getContentX() + getContentWidth() - SCROLLBAR_W
                && my >= getContentY() + TOOLBAR_H + ROW_H
                && my <= getContentY() + getContentHeight() - STATUS_BAR_H;
    }

    // Геттер текущего пути — для DesktopScreen
    public String getCurrentPath() { return currentPath; }
}
