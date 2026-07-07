// src/main/java/com/m1ght/mtc/client/gui/desktop/IconGrid.java

package com.m1ght.mtc.client.gui.desktop;

import com.m1ght.mtc.client.gui.MTCColors;
import com.m1ght.mtc.client.gui.MTCSizes;
import com.m1ght.mtc.common.filesystem.FileSystem;
import com.m1ght.mtc.common.filesystem.MFile;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public class IconGrid {

    // ============================================================
    // ТИПЫ ИКОНОК
    // ============================================================

    public enum IconType {
        MY_COMPUTER,
        NOTEPAD,
        BROWSER,
        FILE_TXT
    }

    // ============================================================
    // КЛАСС ОДНОЙ ИКОНКИ
    // ============================================================

    public static class DesktopIcon {
        public final IconType type;
        public final String   label;
        public final ResourceLocation texture;
        public final MFile file;

        // Ячейка сетки рабочего стола (колонка/ряд)
        public int     col, row;
        // Пиксельные координаты (вычисляются из ячейки; во время drag — следуют за курсором)
        public int     x, y;
        public boolean selected = false;

        // Конструктор системной иконки
        public DesktopIcon(IconType type, String label,
                           ResourceLocation texture, int col, int row,
                           int x, int y) {
            this.type    = type;
            this.label   = label;
            this.texture = texture;
            this.file    = null;
            this.col     = col;
            this.row     = row;
            this.x       = x;
            this.y       = y;
        }

        // Конструктор иконки файла
        public DesktopIcon(MFile file, ResourceLocation texture,
                           int col, int row, int x, int y) {
            this.type    = IconType.FILE_TXT;
            this.label   = file.getFullName();
            this.texture = texture;
            this.file    = file;
            this.col     = col;
            this.row     = row;
            this.x       = x;
            this.y       = y;
        }
    }

    // ============================================================
    // ТЕКСТУРЫ
    // ============================================================

    private static final ResourceLocation ICON_MY_COMPUTER =
            new ResourceLocation("mtc", "textures/gui/icons/my_computer.png");
    private static final ResourceLocation ICON_NOTEPAD =
            new ResourceLocation("mtc", "textures/gui/icons/notepad.png");
    private static final ResourceLocation ICON_BROWSER =
            new ResourceLocation("mtc", "textures/gui/icons/browser.png");
    private static final ResourceLocation ICON_TXT =
            new ResourceLocation("mtc", "textures/gui/icons/txt_file.png");

    // ============================================================
    // СЕТКА РАБОЧЕГО СТОЛА
    // ============================================================

    // Размер одной ячейки сетки (отступы уменьшены — больше точек под иконки)
    private static final int GRID_CELL_W = MTCSizes.ICON_SIZE + MTCSizes.ICON_GAP_X;
    private static final int GRID_CELL_H = MTCSizes.ICON_TOTAL_H + MTCSizes.ICON_GAP_Y;

    // Отступ сетки от краёв экрана
    private static final int GRID_MARGIN_LEFT = MTCSizes.ICON_MARGIN_LEFT;
    private static final int GRID_MARGIN_TOP  = MTCSizes.ICON_MARGIN_TOP;

    // Размеры экрана — нужны для расчёта сетки
    private int screenW = 800;
    private int screenH = 600;

    // ============================================================
    // СОСТОЯНИЕ
    // ============================================================

    private final List<DesktopIcon> systemIcons = new ArrayList<>();
    private final List<DesktopIcon> fileIcons   = new ArrayList<>();

    // ============================================================
    // DRAG AND DROP
    // ============================================================

    // Иконка которую сейчас тащим
    private DesktopIcon draggingIcon    = null;

    // Смещение курсора от угла иконки при начале перетаскивания
    private int         dragOffsetX     = 0;
    private int         dragOffsetY     = 0;

    // Позиция иконки ДО перетаскивания — для отмены
    private int         dragOrigX       = 0;
    private int         dragOrigY       = 0;

    // Минимальное расстояние для начала drag
    private static final int DRAG_THRESHOLD = 4;

    // Начальная позиция клика
    private int         dragStartMouseX = 0;
    private int         dragStartMouseY = 0;
    private DesktopIcon dragCandidate   = null;
    private boolean     isDragging      = false;

    // Уведомили ли уже о глобальном drag
    private boolean globalDragNotified = false;

    // ============================================================
    // ДВОЙНОЙ КЛИК
    // ============================================================

    private long      lastClickTime   = 0;
    private IconType  lastClickedType = null;
    private MFile     lastClickedFile = null;

    private static final long DOUBLE_CLICK_MS = 400;

    // ============================================================
    // ИНТЕРФЕЙСЫ
    // ============================================================

    public interface IconGridListener {
        void onIconDoubleClick(IconType type);
    }

    public interface FileIconListener {
        void onFileDoubleClick(MFile file);
    }

    public interface FileIconRightClickListener {
        void onFileRightClick(MFile file, int mouseX, int mouseY);
    }

    // Глобальный drag — уведомляет DesktopScreen
    public interface GlobalDragListener {
        // Начали тащить файл
        void onFileDragStart(MFile file, String sourcePath);
        // Отменили drag (бросили на рабочий стол)
        void onFileDragCancel();
    }

    // Уведомление об изменении позиции иконки на столе — нужно сохранить ФС
    public interface IconPositionListener {
        void onIconPositionChanged();
    }

    // ============================================================
    // СЛУШАТЕЛИ
    // ============================================================

    private final IconGridListener           iconListener;
    private final FileIconListener           fileListener;
    private final FileIconRightClickListener fileRightClickListener;
    private       GlobalDragListener         globalDragListener = null;
    private       IconPositionListener       positionListener   = null;

    // ============================================================
    // КОНСТРУКТОР
    // ============================================================

    public IconGrid(IconGridListener iconListener,
                    FileIconListener fileListener,
                    FileIconRightClickListener fileRightClickListener) {
        this.iconListener           = iconListener;
        this.fileListener           = fileListener;
        this.fileRightClickListener = fileRightClickListener;
        initSystemIcons();
    }

    // ============================================================
    // УСТАНОВКА РАЗМЕРОВ ЭКРАНА И СЛУШАТЕЛЯ
    // ============================================================

    public void setScreenSize(int w, int h) {
        this.screenW = w;
        this.screenH = h;
    }

    public void setGlobalDragListener(GlobalDragListener listener) {
        this.globalDragListener = listener;
    }

    public void setPositionListener(IconPositionListener listener) {
        this.positionListener = listener;
    }

    // Найти ближайшую свободную ячейку к пиксельной точке (для контекстного меню
    // рабочего стола — файл появляется у места, где открыли меню).
    public int[] reserveCellAt(int pixelX, int pixelY) {
        return snapToCell(pixelX, pixelY, null);
    }

    // Найти ближайшую свободную ячейку от верхнего-левого угла (для кнопки Пуск).
    // Колонка 0 занята системными иконками, поэтому начинаем с колонки 1.
    public int[] reserveCellTopLeft() {
        return findFreeCellFrom(1, 0, null);
    }

    // ============================================================
    // ИНИЦИАЛИЗАЦИЯ СИСТЕМНЫХ ИКОНОК
    // ============================================================

    private void initSystemIcons() {
        // Системные иконки занимают первую колонку (col 0), ряды 0 и 1
        systemIcons.add(new DesktopIcon(
                IconType.MY_COMPUTER, "Мой компьютер",
                ICON_MY_COMPUTER,
                0, 0,
                cellToPixelX(0), cellToPixelY(0)
        ));

        systemIcons.add(new DesktopIcon(
                IconType.NOTEPAD, "Блокнот",
                ICON_NOTEPAD,
                0, 1,
                cellToPixelX(0), cellToPixelY(1)
        ));

        systemIcons.add(new DesktopIcon(
                IconType.BROWSER, "Браузер",
                ICON_BROWSER,
                0, 2,
                cellToPixelX(0), cellToPixelY(2)
        ));
    }

    // ============================================================
    // СОХРАНЕНИЕ ПОЗИЦИЙ СИСТЕМНЫХ ИКОНОК (в состояние рабочего стола)
    // ============================================================

    // Экспорт: "type=col,row;..." для системных иконок
    public String exportSystemPositions() {
        StringBuilder sb = new StringBuilder();
        for (DesktopIcon ic : systemIcons) {
            sb.append(ic.type.name()).append('=')
                    .append(ic.col).append(',').append(ic.row).append(';');
        }
        return sb.toString();
    }

    // Импорт сохранённых позиций системных иконок
    public void importSystemPositions(String data) {
        if (data == null || data.isEmpty()) return;
        for (String part : data.split(";")) {
            if (part.isEmpty()) continue;
            int eq = part.indexOf('=');
            int comma = part.indexOf(',');
            if (eq < 0 || comma < 0) continue;
            String typeName = part.substring(0, eq);
            try {
                int col = Integer.parseInt(part.substring(eq + 1, comma));
                int row = Integer.parseInt(part.substring(comma + 1));
                IconType t = IconType.valueOf(typeName);
                for (DesktopIcon ic : systemIcons) {
                    if (ic.type == t) {
                        ic.col = col; ic.row = row;
                        ic.x = cellToPixelX(col); ic.y = cellToPixelY(row);
                    }
                }
            } catch (Exception ignored) {}
        }
    }

    // ============================================================
    // ПЕРЕВОД ЯЧЕЙКА <-> ПИКСЕЛИ
    // ============================================================

    private int cellToPixelX(int col) {
        return GRID_MARGIN_LEFT + col * GRID_CELL_W;
    }

    private int cellToPixelY(int row) {
        return GRID_MARGIN_TOP + row * GRID_CELL_H;
    }

    // Максимальное число рядов, помещающихся по высоте экрана
    private int getMaxRows() {
        // Доступная высота под иконки (от верхнего отступа до панели задач)
        int available = screenH - GRID_MARGIN_TOP - MTCSizes.TASKBAR_HEIGHT;

        // Ряд годен, если влезает иконка + строка подписи (без нижнего паддинга).
        // Так сетка дотягивается до низа, но подпись не залезает под панель задач.
        // top(n) = (n-1)*GRID_CELL_H, нужно: top + ICON_SIZE + ICON_LABEL_H <= available
        int rowNeeded = MTCSizes.ICON_SIZE + MTCSizes.ICON_LABEL_H;
        if (available < rowNeeded) return 1;
        return 1 + (available - rowNeeded) / GRID_CELL_H;
    }

    // ============================================================
    // ОБНОВЛЕНИЕ ИКОНОК ФАЙЛОВ
    // ============================================================

    public void setFileIcons(List<MFile> files) {
        fileIcons.clear();

        // Сначала размещаем файлы с сохранённой позицией,
        // затем авто-раскладываем остальные по свободным ячейкам.
        List<MFile> needAutoPlace = new ArrayList<>();

        for (MFile file : files) {
            if (file.getExtension() != MFile.Extension.TXT) continue;

            if (file.hasDeskPos()) {
                int col = file.getDeskCol();
                int row = file.getDeskRow();

                // Если сохранённая ячейка уже занята (системной иконкой или
                // другим файлом) — берём ближайшую свободную и обновляем позицию
                if (isCellOccupied(null, col, row)) {
                    int[] free = findFreeCellFrom(Math.max(1, col), 0, null);
                    col = free[0];
                    row = free[1];
                    file.setDeskPos(col, row);
                }

                fileIcons.add(new DesktopIcon(
                        file, ICON_TXT, col, row,
                        cellToPixelX(col), cellToPixelY(row)));
            } else {
                needAutoPlace.add(file);
            }
        }

        // Авто-раскладка: ищем ближайшую свободную ячейку от верха,
        // начиная со второй колонки (первая занята системными иконками)
        for (MFile file : needAutoPlace) {
            int[] cell = findFreeCellFrom(1, 0, null);
            int col = cell[0];
            int row = cell[1];
            file.setDeskPos(col, row);
            fileIcons.add(new DesktopIcon(
                    file, ICON_TXT, col, row,
                    cellToPixelX(col), cellToPixelY(row)));
        }
    }

    // ============================================================
    // СЕТКА — привязка к ближайшей свободной ячейке
    // ============================================================

    // Привязывает пиксельные координаты к ближайшей свободной ячейке.
    // Возвращает {col, row}.
    private int[] snapToCell(int pixelX, int pixelY, DesktopIcon movingIcon) {
        int col = Math.round((float)(pixelX - GRID_MARGIN_LEFT) / GRID_CELL_W);
        int row = Math.round((float)(pixelY - GRID_MARGIN_TOP)  / GRID_CELL_H);

        col = Math.max(0, col);
        row = Math.max(0, Math.min(row, getMaxRows() - 1));

        if (!isCellOccupied(movingIcon, col, row)) {
            return new int[]{col, row};
        }

        // Ищем ближайшую свободную ячейку по спирали
        for (int radius = 1; radius < 40; radius++) {
            for (int dc = -radius; dc <= radius; dc++) {
                for (int dr = -radius; dr <= radius; dr++) {
                    if (Math.abs(dc) != radius && Math.abs(dr) != radius) continue;

                    int tryCol = col + dc;
                    int tryRow = row + dr;
                    if (tryCol < 0 || tryRow < 0) continue;

                    if (!isCellOccupied(movingIcon, tryCol, tryRow)) {
                        return new int[]{tryCol, tryRow};
                    }
                }
            }
        }

        // Не нашли — возвращаем исходную ячейку перетаскиваемой иконки
        return new int[]{
                movingIcon != null ? movingIcon.col : col,
                movingIcon != null ? movingIcon.row : row
        };
    }

    // Ищет первую свободную ячейку, двигаясь по колонкам сверху вниз,
    // начиная со startCol/startRow. Используется для авто-раскладки и
    // создания файла «в ближайшем свободном месте».
    public int[] findFreeCellFrom(int startCol, int startRow, DesktopIcon ignore) {
        int maxRows = getMaxRows();
        for (int col = startCol; col < startCol + 100; col++) {
            int row0 = (col == startCol) ? startRow : 0;
            for (int row = row0; row < maxRows; row++) {
                if (!isCellOccupied(ignore, col, row)) {
                    return new int[]{col, row};
                }
            }
        }
        return new int[]{startCol, startRow};
    }

    // Проверяем занята ли ячейка (col,row) какой-либо иконкой кроме movingIcon
    private boolean isCellOccupied(DesktopIcon movingIcon, int col, int row) {
        for (DesktopIcon icon : getAllIcons()) {
            if (icon == movingIcon) continue;
            if (icon.col == col && icon.row == row) return true;
        }
        return false;
    }

    // ============================================================
    // РЕНДЕР
    // ============================================================

    public void render(GuiGraphics graphics, Font font,
                       int mouseX, int mouseY) {
        DesktopIcon selectedIcon = null;

        // Рисуем все иконки кроме той что тащим и кроме выделенной.
        // Выделенную рисуем последней — чтобы её полное имя было поверх соседей.
        for (DesktopIcon icon : systemIcons) {
            if (icon == draggingIcon) continue;
            if (icon.selected) { selectedIcon = icon; continue; }
            renderIcon(graphics, font, icon, mouseX, mouseY);
        }
        for (DesktopIcon icon : fileIcons) {
            if (icon == draggingIcon) continue;
            if (icon.selected) { selectedIcon = icon; continue; }
            renderIcon(graphics, font, icon, mouseX, mouseY);
        }

        // Выделенная иконка — поверх остальных (полное имя читается)
        if (selectedIcon != null && selectedIcon != draggingIcon) {
            renderIcon(graphics, font, selectedIcon, mouseX, mouseY);
        }

        // Тянущаяся иконка — поверх всех
        if (isDragging && draggingIcon != null) {
            renderDraggingIcon(graphics, font, mouseX, mouseY);
        }
    }

    // Рисуем одну иконку
    private void renderIcon(GuiGraphics graphics, Font font,
                            DesktopIcon icon, int mouseX, int mouseY) {
        boolean hovered = isOverIcon(mouseX, mouseY, icon);

        // Фон выделения
        if (icon.selected || hovered) {
            graphics.fill(
                    icon.x - 2, icon.y - 2,
                    icon.x + MTCSizes.ICON_SIZE + 2,
                    icon.y + MTCSizes.ICON_SIZE + 2,
                    MTCColors.ICON_SELECTED
            );
        }

        // Цветной квадрат вместо текстуры
        int color = switch (icon.type) {
            case MY_COMPUTER -> 0xFF4080FF;
            case NOTEPAD     -> 0xFFFFFF80;
            case BROWSER     -> 0xFF40C0A0;
            case FILE_TXT    -> 0xFFFFFFFF;
        };
        graphics.fill(icon.x, icon.y,
                icon.x + MTCSizes.ICON_SIZE,
                icon.y + MTCSizes.ICON_SIZE,
                color);

        // Линии для .txt
        if (icon.type == IconType.FILE_TXT) {
            graphics.fill(icon.x + 4, icon.y + 8,
                    icon.x + MTCSizes.ICON_SIZE - 4, icon.y + 9,
                    0xFFAAAAAA);
            graphics.fill(icon.x + 4, icon.y + 12,
                    icon.x + MTCSizes.ICON_SIZE - 4, icon.y + 13,
                    0xFFAAAAAA);
            graphics.fill(icon.x + 4, icon.y + 16,
                    icon.x + MTCSizes.ICON_SIZE - 8, icon.y + 17,
                    0xFFAAAAAA);
        }

        // Подпись
        renderIconLabel(graphics, font, icon, icon.x, icon.y, false);
    }

    // Рисуем тянущуюся иконку полупрозрачно
    private void renderDraggingIcon(GuiGraphics graphics, Font font,
                                    int mouseX, int mouseY) {
        int drawX = mouseX - dragOffsetX;
        int drawY = mouseY - dragOffsetY;

        // Полупрозрачный фон
        graphics.fill(
                drawX - 2, drawY - 2,
                drawX + MTCSizes.ICON_SIZE + 2,
                drawY + MTCSizes.ICON_SIZE + 2,
                0x660000AA
        );

        // Полупрозрачная иконка
        int color = switch (draggingIcon.type) {
            case MY_COMPUTER -> 0x664080FF;
            case NOTEPAD     -> 0x66FFFF80;
            case BROWSER     -> 0x6640C0A0;
            case FILE_TXT    -> 0x66FFFFFF;
        };
        graphics.fill(drawX, drawY,
                drawX + MTCSizes.ICON_SIZE,
                drawY + MTCSizes.ICON_SIZE,
                color);

        // Линии для .txt
        if (draggingIcon.type == IconType.FILE_TXT) {
            graphics.fill(drawX + 4, drawY + 8,
                    drawX + MTCSizes.ICON_SIZE - 4, drawY + 9,
                    0x66AAAAAA);
            graphics.fill(drawX + 4, drawY + 12,
                    drawX + MTCSizes.ICON_SIZE - 4, drawY + 13,
                    0x66AAAAAA);
            graphics.fill(drawX + 4, drawY + 16,
                    drawX + MTCSizes.ICON_SIZE - 8, drawY + 17,
                    0x66AAAAAA);
        }

        // Подпись полупрозрачная
        renderIconLabel(graphics, font, draggingIcon, drawX, drawY, true);

        // Показываем куда встанет иконка — контур целевой ячейки
        int[] cell = snapToCell(
                drawX + MTCSizes.ICON_SIZE / 2,
                drawY + MTCSizes.ICON_SIZE / 2,
                draggingIcon
        );
        int snapX = cellToPixelX(cell[0]);
        int snapY = cellToPixelY(cell[1]);
        // Контур целевой ячейки
        graphics.fill(snapX - 1, snapY - 1,
                snapX + MTCSizes.ICON_SIZE + 1, snapY,
                0xAAFFFFFF);
        graphics.fill(snapX - 1, snapY + MTCSizes.ICON_SIZE,
                snapX + MTCSizes.ICON_SIZE + 1,
                snapY + MTCSizes.ICON_SIZE + 1,
                0xAAFFFFFF);
        graphics.fill(snapX - 1, snapY,
                snapX, snapY + MTCSizes.ICON_SIZE,
                0xAAFFFFFF);
        graphics.fill(snapX + MTCSizes.ICON_SIZE, snapY,
                snapX + MTCSizes.ICON_SIZE + 1,
                snapY + MTCSizes.ICON_SIZE,
                0xAAFFFFFF);
    }

    // Подпись под иконкой
    private void renderIconLabel(GuiGraphics graphics, Font font,
                                 DesktopIcon icon, int drawX, int drawY,
                                 boolean transparent) {
        // Выделенная иконка показывает полное имя, остальные — обрезанное.
        // Обрезаем по ширине ячейки, чтобы подписи соседей не налезали друг на друга.
        boolean showFull = !transparent && icon.selected;

        String label = icon.label;
        int    maxW  = GRID_CELL_W - 2;
        int    labelY = drawY + MTCSizes.ICON_SIZE + 2;

        if (!showFull) {
            while (font.width(label) > maxW && label.length() > 3) {
                label = label.substring(0, label.length() - 4) + "...";
            }
        }

        int textX = drawX + (MTCSizes.ICON_SIZE - font.width(label)) / 2;

        // Фон-плашка под подписью (у выделенной — чтобы полное имя читалось поверх соседей)
        if (showFull) {
            graphics.fill(textX - 1, labelY - 1,
                    textX + font.width(label) + 1, labelY + 9,
                    MTCColors.ICON_SELECTED);
        }

        int textColor = transparent ? 0x88FFFFFF : MTCColors.ICON_LABEL;
        graphics.drawString(font, label, textX, labelY, textColor, false);
    }

    // ============================================================
    // ОБРАБОТКА КЛИКОВ
    // ============================================================

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int mx = (int) mouseX;
        int my = (int) mouseY;

        List<DesktopIcon> allIcons = getAllIcons();

        // ПКМ
        if (button == 1) {
            for (DesktopIcon icon : allIcons) {
                if (isOverIcon(mx, my, icon)) {
                    allIcons.forEach(ic -> ic.selected = false);
                    icon.selected = true;

                    if (icon.type == IconType.FILE_TXT && icon.file != null) {
                        fileRightClickListener.onFileRightClick(
                                icon.file, mx, my);
                    }
                    return true;
                }
            }
            return false;
        }

        // ЛКМ — запоминаем кандидата на drag
        for (DesktopIcon icon : allIcons) {
            if (isOverIcon(mx, my, icon)) {
                dragCandidate   = icon;
                dragStartMouseX = mx;
                dragStartMouseY = my;
                dragOffsetX     = mx - icon.x;
                dragOffsetY     = my - icon.y;

                allIcons.forEach(ic -> ic.selected = false);
                icon.selected = true;
                return true;
            }
        }

        // Клик на пустое место
        allIcons.forEach(ic -> ic.selected = false);
        dragCandidate = null;
        return false;
    }

    // ============================================================
    // ПЕРЕТАСКИВАНИЕ
    // ============================================================

    public boolean mouseDragged(double mouseX, double mouseY,
                                int button, double dragX, double dragY) {
        int mx = (int) mouseX;
        int my = (int) mouseY;

        if (button != 0 || dragCandidate == null) return false;

        // Проверяем порог
        if (!isDragging) {
            int dx = Math.abs(mx - dragStartMouseX);
            int dy = Math.abs(my - dragStartMouseY);
            if (dx > DRAG_THRESHOLD || dy > DRAG_THRESHOLD) {
                isDragging         = true;
                draggingIcon       = dragCandidate;
                dragOrigX          = draggingIcon.x;
                dragOrigY          = draggingIcon.y;
                globalDragNotified = false;
            }
        }

        if (isDragging && draggingIcon != null) {
            // Двигаем иконку за курсором
            draggingIcon.x = mx - dragOffsetX;
            draggingIcon.y = my - dragOffsetY;

            // Уведомляем о глобальном drag файла — один раз
            if (!globalDragNotified
                    && draggingIcon.type == IconType.FILE_TXT
                    && draggingIcon.file != null
                    && globalDragListener != null) {
                globalDragListener.onFileDragStart(
                        draggingIcon.file,
                        FileSystem.FOLDER_DOCUMENTS
                );
                globalDragNotified = true;
            }

            return true;
        }

        return false;
    }

    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        int mx = (int) mouseX;
        int my = (int) mouseY;

        if (button != 0) return false;

        if (isDragging && draggingIcon != null) {
            DesktopIcon released = draggingIcon;

            // Привязываем к ближайшей свободной ячейке
            int[] cell = snapToCell(
                    mx - dragOffsetX + MTCSizes.ICON_SIZE / 2,
                    my - dragOffsetY + MTCSizes.ICON_SIZE / 2,
                    released
            );
            released.col = cell[0];
            released.row = cell[1];
            released.x   = cellToPixelX(cell[0]);
            released.y   = cellToPixelY(cell[1]);

            // Запоминаем позицию в файле (для сохранения в NBT)
            boolean fileMoved = released.type == IconType.FILE_TXT
                    && released.file != null;
            if (fileMoved) {
                released.file.setDeskPos(cell[0], cell[1]);
            }

            // Сбрасываем состояние
            isDragging         = false;
            draggingIcon       = null;
            dragCandidate      = null;
            globalDragNotified = false;

            // Уведомляем об отмене глобального drag
            // (DesktopScreen сам разберётся — попали в проводник или нет)
            if (globalDragListener != null) {
                globalDragListener.onFileDragCancel();
            }

            // Уведомляем что позиция иконки на столе изменилась — нужно сохранить
            // (и для файлов, и для системных иконок)
            if (positionListener != null) {
                positionListener.onIconPositionChanged();
            }

            return true;
        }

        // Не было drag — обрабатываем как клик
        if (dragCandidate != null) {
            handleClickRelease(dragCandidate, mx, my);
            dragCandidate = null;
        }

        return false;
    }

    // Одиночный / двойной клик при отпускании
    private void handleClickRelease(DesktopIcon icon, int mx, int my) {
        long now = System.currentTimeMillis();

        if (icon.type == IconType.FILE_TXT) {
            if (icon.file == lastClickedFile
                    && now - lastClickTime < DOUBLE_CLICK_MS) {
                fileListener.onFileDoubleClick(icon.file);
                lastClickTime   = 0;
                lastClickedFile = null;
            } else {
                lastClickTime   = now;
                lastClickedFile = icon.file;
                lastClickedType = null;
            }
        } else {
            if (icon.type == lastClickedType
                    && now - lastClickTime < DOUBLE_CLICK_MS) {
                iconListener.onIconDoubleClick(icon.type);
                lastClickTime   = 0;
                lastClickedType = null;
            } else {
                lastClickTime   = now;
                lastClickedType = icon.type;
                lastClickedFile = null;
            }
        }
    }

    // ============================================================
    // ПРОВЕРКА ПОПАДАНИЯ
    // ============================================================

    private boolean isOverIcon(int mx, int my, DesktopIcon icon) {
        return mx >= icon.x
                && mx <= icon.x + MTCSizes.ICON_SIZE
                && my >= icon.y
                && my <= icon.y + MTCSizes.ICON_TOTAL_H;
    }

    // ============================================================
    // ВСПОМОГАТЕЛЬНЫЕ
    // ============================================================

    private List<DesktopIcon> getAllIcons() {
        List<DesktopIcon> all = new ArrayList<>();
        all.addAll(systemIcons);
        all.addAll(fileIcons);
        return all;
    }

    // Есть ли активный drag файла
    public boolean isFileDragging() {
        return isDragging
                && draggingIcon != null
                && draggingIcon.type == IconType.FILE_TXT;
    }

    // Текущая позиция тянущейся иконки
    public int getDraggingIconX() {
        return draggingIcon != null ? draggingIcon.x : 0;
    }

    public int getDraggingIconY() {
        return draggingIcon != null ? draggingIcon.y : 0;
    }
}
