// src/main/java/com/m1ght/mtc/client/gui/windows/BaseWindow.java

package com.m1ght.mtc.client.gui.windows;

import com.m1ght.mtc.client.gui.MTCColors;
import com.m1ght.mtc.client.gui.MTCSizes;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public abstract class BaseWindow {

    // ============================================================
    // РАЗМЕРЫ ЭКРАНА
    // ============================================================

    // Размеры экрана — нужны для разворачивания окна
    private final int screenW;
    private final int screenH;

    // ============================================================
    // СОСТОЯНИЕ ОКНА
    // ============================================================

    // Позиция и размер окна
    protected int x, y, width, height;

    // Заголовок окна
    protected final String title;

    // Свёрнуто ли окно
    private boolean minimized = false;

    // Развёрнуто ли окно на весь экран
    private boolean maximized = false;

    // Активно ли окно (в фокусе)
    private boolean focused = false;

    // Закрыто ли окно
    private boolean closed = false;

    // ============================================================
    // ПЕРЕТАСКИВАНИЕ
    // ============================================================

    // Перетаскивается ли окно прямо сейчас
    private boolean dragging = false;

    // Смещение курсора от угла окна при начале перетаскивания
    private int dragOffsetX = 0;
    private int dragOffsetY = 0;

    // Позиция и размер до разворачивания (чтобы вернуть обратно)
    private int savedX, savedY, savedW, savedH;

    // ============================================================
    // ИЗМЕНЕНИЕ РАЗМЕРА (за любую грань/угол)
    // ============================================================

    // Активные грани изменения размера (битовая маска). 0 = сейчас не ресайзим.
    private int resizeEdges = 0;

    // Биты граней
    private static final int EDGE_LEFT   = 1;
    private static final int EDGE_RIGHT  = 2;
    private static final int EDGE_TOP    = 4;
    private static final int EDGE_BOTTOM = 8;

    // Ширина зоны захвата у краёв окна (пиксели)
    private static final int RESIZE_BORDER = 4;
    // Размер угловой зоны захвата (чуть больше — удобнее попасть)
    private static final int RESIZE_GRIP = 8;

    // ============================================================
    // КНОПКИ ЗАГОЛОВКА
    // ============================================================

    // Позиции кнопок — пересчитываются при каждом перемещении окна
    private int closeBtnX, closeBtnY;
    private int maxBtnX,   maxBtnY;
    private int minBtnX,   minBtnY;

    // ============================================================
    // КОНСТРУКТОР
    // ============================================================

    public BaseWindow(String title, int x, int y, int width, int height,
                      int screenW, int screenH) {
        this.title   = title;
        this.x       = x;
        this.y       = y;
        this.width   = Math.max(width,  MTCSizes.WINDOW_MIN_W);
        this.height  = Math.max(height, MTCSizes.WINDOW_MIN_H);
        this.screenW = screenW;
        this.screenH = screenH;
        updateButtonPositions();
    }

    // ============================================================
    // ОБНОВЛЕНИЕ ПОЗИЦИЙ КНОПОК
    // ============================================================

    // Пересчитывает позиции кнопок заголовка при перемещении/ресайзе
    private void updateButtonPositions() {
        int btnY = y + (MTCSizes.WINDOW_TITLE_H - MTCSizes.WINDOW_BTN_SIZE) / 2;

        // Кнопка закрыть — крайняя правая
        closeBtnX = x + width - MTCSizes.WINDOW_BTN_SIZE - MTCSizes.WINDOW_BTN_MARGIN;
        closeBtnY = btnY;

        // Кнопка развернуть — левее закрыть
        maxBtnX = closeBtnX - MTCSizes.WINDOW_BTN_SIZE - MTCSizes.WINDOW_BTN_MARGIN;
        maxBtnY = btnY;

        // Кнопка свернуть — левее развернуть
        minBtnX = maxBtnX - MTCSizes.WINDOW_BTN_SIZE - MTCSizes.WINDOW_BTN_MARGIN;
        minBtnY = btnY;
    }

    // ============================================================
    // РЕНДЕР
    // ============================================================

    // BaseWindow.java — в методе render()
    public void render(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        if (closed || minimized) return;

        renderShadow(graphics);
        renderBorder(graphics);
        renderTitleBar(graphics, font, mouseX, mouseY);

        // Передаём mouseX и mouseY в renderContent
        renderContent(graphics, font, mouseX, mouseY);

        // «Ушко» изменения размера в правом-нижнем углу (3 диагональные риски)
        if (!maximized) {
            int gx = x + width;
            int gy = y + height;
            int col = MTCColors.BORDER_DARK;
            for (int i = 1; i <= 3; i++) {
                int off = i * 2;
                graphics.fill(gx - off, gy - 1, gx - off + 1, gy, col);
                graphics.fill(gx - 1, gy - off, gx, gy - off + 1, col);
                graphics.fill(gx - off, gy - 2, gx - 1, gy - 1, col);
            }
        }
    }

    // Тень под окном
    private void renderShadow(GuiGraphics graphics) {
        int shadowOffset = 4;
        graphics.fill(
                x + shadowOffset,
                y + shadowOffset,
                x + width  + shadowOffset,
                y + height + shadowOffset,
                MTCColors.SHADOW
        );
    }

    // Рамка окна в стиле Win95 (3D эффект)
    private void renderBorder(GuiGraphics graphics) {
        // Основной фон окна
        graphics.fill(x, y, x + width, y + height, MTCColors.WINDOW_BG);

        // Светлая грань сверху и слева (внешняя)
        graphics.fill(x, y, x + width, y + 1,      MTCColors.BORDER_LIGHT);
        graphics.fill(x, y, x + 1,     y + height, MTCColors.BORDER_LIGHT);

        // Тёмная грань снизу и справа (внешняя)
        graphics.fill(x,           y + height - 1, x + width, y + height, MTCColors.BORDER_DARKEST);
        graphics.fill(x + width - 1, y,            x + width, y + height, MTCColors.BORDER_DARKEST);

        // Светлая грань сверху и слева (внутренняя)
        graphics.fill(x + 1, y + 1, x + width - 1, y + 2,      MTCColors.BORDER_LIGHT);
        graphics.fill(x + 1, y + 1, x + 2,          y + height - 1, MTCColors.BORDER_LIGHT);

        // Тёмная грань снизу и справа (внутренняя)
        graphics.fill(x + 1,         y + height - 2, x + width - 1, y + height - 1, MTCColors.BORDER_DARK);
        graphics.fill(x + width - 2, y + 1,          x + width - 1, y + height - 1, MTCColors.BORDER_DARK);
    }

    // Заголовок окна с кнопками
    private void renderTitleBar(GuiGraphics graphics, Font font,
                                int mouseX, int mouseY) {
        // Цвет заголовка зависит от фокуса
        int titleColor = focused
                ? MTCColors.TITLE_ACTIVE_LEFT
                : MTCColors.TITLE_INACTIVE_LEFT;

        // Фон заголовка
        graphics.fill(
                x + 2,
                y + 2,
                x + width - 2,
                y + MTCSizes.WINDOW_TITLE_H,
                titleColor
        );

        // Текст заголовка
        int textColor = focused
                ? MTCColors.TITLE_TEXT_ACTIVE
                : MTCColors.TITLE_TEXT_INACTIVE;

        graphics.drawString(font, title,
                x + 6,
                y + (MTCSizes.WINDOW_TITLE_H - 8) / 2 + 1,
                textColor, false);

        // Три кнопки управления окном
        renderTitleButton(graphics, font,
                minBtnX, minBtnY, "_",
                mouseX, mouseY, false);

        renderTitleButton(graphics, font,
                maxBtnX, maxBtnY, maximized ? "❐" : "□",
                mouseX, mouseY, false);

        renderTitleButton(graphics, font,
                closeBtnX, closeBtnY, "X",
                mouseX, mouseY, true);
    }

    // Одна кнопка в заголовке (свернуть/развернуть/закрыть)
    private void renderTitleButton(GuiGraphics graphics, Font font,
                                   int bx, int by, String label,
                                   int mouseX, int mouseY,
                                   boolean isCloseBtn) {
        int size    = MTCSizes.WINDOW_BTN_SIZE;
        boolean hovered = mouseX >= bx && mouseX <= bx + size
                && mouseY >= by && mouseY <= by + size;

        // Фон кнопки
        graphics.fill(bx, by, bx + size, by + size,
                hovered ? MTCColors.BUTTON_PRESSED_BG : MTCColors.BUTTON_BG);

        // 3D рамка кнопки
        graphics.fill(bx,          by,          bx + size, by + 1,    MTCColors.BORDER_LIGHT);
        graphics.fill(bx,          by,          bx + 1,    by + size, MTCColors.BORDER_LIGHT);
        graphics.fill(bx,          by + size - 1, bx + size, by + size, MTCColors.BORDER_DARKEST);
        graphics.fill(bx + size - 1, by,          bx + size, by + size, MTCColors.BORDER_DARKEST);

        // Текст кнопки по центру
        int textW = font.width(label);
        graphics.drawString(font, label,
                bx + (size - textW) / 2,
                by + (size - 8) / 2,
                isCloseBtn && hovered ? MTCColors.ERROR : MTCColors.TEXT,
                false);
    }

    // Содержимое окна — реализуется в каждом приложении отдельно
    protected abstract void renderContent(GuiGraphics graphics, Font font,
                                          int mouseX, int mouseY);

    // ============================================================
    // ОБРАБОТКА МЫШИ
    // ============================================================

    // Клик мыши
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (closed || minimized) {
            return false;
        }

        int mx = (int) mouseX;
        int my = (int) mouseY;

        // Кнопка закрыть
        if (isOverButton(mx, my, closeBtnX, closeBtnY)) {
            close();
            return true;
        }

        // Кнопка развернуть
        if (isOverButton(mx, my, maxBtnX, maxBtnY)) {
            toggleMaximize();
            return true;
        }

        // Кнопка свернуть
        if (isOverButton(mx, my, minBtnX, minBtnY)) {
            minimize();
            return true;
        }

        // Изменение размера за грань/угол — приоритетнее заголовка и содержимого
        if (!maximized) {
            int edges = detectResizeEdges(mx, my);
            if (edges != 0) {
                resizeEdges = edges;
                return true;
            }
        }

        // Заголовок — перетаскивание
        if (isOverTitleBar(mx, my)) {
            dragging    = true;
            dragOffsetX = mx - x;
            dragOffsetY = my - y;
            return true;
        }

        // Содержимое
        if (isOverWindow(mx, my)) {
            return onContentClicked(mx, my, button);
        }

        return false;
    }

    // Определяет, за какие грани/углы ухватился курсор (битовая маска).
    // Угловые зоны крупнее (RESIZE_GRIP), боковые — тонкая полоса (RESIZE_BORDER).
    private int detectResizeEdges(int mx, int my) {
        // Курсор должен быть в пределах окна (или вплотную у краёв)
        if (mx < x - 1 || mx > x + width + 1 || my < y - 1 || my > y + height + 1) {
            return 0;
        }
        int edges = 0;
        boolean nearLeft   = mx <= x + RESIZE_BORDER;
        boolean nearRight  = mx >= x + width  - RESIZE_BORDER;
        boolean nearTop    = my <= y + RESIZE_BORDER;
        boolean nearBottom = my >= y + height - RESIZE_BORDER;

        // Углы — расширенная зона захвата
        boolean cTL = mx <= x + RESIZE_GRIP && my <= y + RESIZE_GRIP;
        boolean cTR = mx >= x + width  - RESIZE_GRIP && my <= y + RESIZE_GRIP;
        boolean cBL = mx <= x + RESIZE_GRIP && my >= y + height - RESIZE_GRIP;
        boolean cBR = mx >= x + width  - RESIZE_GRIP && my >= y + height - RESIZE_GRIP;

        if (cTL) return EDGE_TOP | EDGE_LEFT;
        if (cTR) return EDGE_TOP | EDGE_RIGHT;
        if (cBL) return EDGE_BOTTOM | EDGE_LEFT;
        if (cBR) return EDGE_BOTTOM | EDGE_RIGHT;

        if (nearLeft)   edges |= EDGE_LEFT;
        if (nearRight)  edges |= EDGE_RIGHT;
        if (nearTop)    edges |= EDGE_TOP;
        if (nearBottom) edges |= EDGE_BOTTOM;
        return edges;
    }

    // Перемещение мыши — двигаем или меняем размер окна
    public boolean mouseDragged(double mouseX, double mouseY,
                                int button, double dragX, double dragY) {
        if (resizeEdges != 0 && !maximized) {
            applyResize((int) mouseX, (int) mouseY);
            updateButtonPositions();
            onResized();
            return true;
        }
        if (dragging && !maximized) {
            x = (int) mouseX - dragOffsetX;
            y = (int) mouseY - dragOffsetY;
            updateButtonPositions();
            return true;
        }
        return false;
    }

    // Применяет изменение размера по активным граням, удерживая противоположную грань
    private void applyResize(int mouseX, int mouseY) {
        int right  = x + width;   // фиксируем при тяге левой грани
        int bottom = y + height;  // фиксируем при тяге верхней грани

        if ((resizeEdges & EDGE_RIGHT) != 0) {
            width = Math.max(MTCSizes.WINDOW_MIN_W, mouseX - x);
        }
        if ((resizeEdges & EDGE_BOTTOM) != 0) {
            height = Math.max(MTCSizes.WINDOW_MIN_H, mouseY - y);
        }
        if ((resizeEdges & EDGE_LEFT) != 0) {
            int newX = Math.min(mouseX, right - MTCSizes.WINDOW_MIN_W);
            width = right - newX;
            x = newX;
        }
        if ((resizeEdges & EDGE_TOP) != 0) {
            int newY = Math.min(mouseY, bottom - MTCSizes.WINDOW_MIN_H);
            height = bottom - newY;
            y = newY;
        }
    }

    // Отпустили кнопку мыши — останавливаем перетаскивание/ресайз
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragging || resizeEdges != 0) {
            dragging = false;
            resizeEdges = 0;
            return true;
        }
        return false;
    }

    // Переопределяется наследниками: пересчитать внутреннюю раскладку/скролл
    protected void onResized() {}

    // Скролл колёсиком — переопределяется в наследниках
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return false;
    }

    // ============================================================
    // ДЕЙСТВИЯ С ОКНОМ
    // ============================================================

    // Закрыть
    public void close() {
        closed = true;
    }

    // Свернуть
    public void minimize() {
        minimized = true;
        focused   = false;
    }

    // Восстановить
    public void restore() {
        minimized = false;
    }

    // Развернуть/свернуть на весь экран
    public void toggleMaximize() {
        if (maximized) {
            x      = savedX;
            y      = savedY;
            width  = savedW;
            height = savedH;
        } else {
            savedX = x;
            savedY = y;
            savedW = width;
            savedH = height;
            x      = 0;
            y      = 0;
            width  = screenW;
            height = screenH - MTCSizes.TASKBAR_HEIGHT;
        }
        maximized = !maximized;
        updateButtonPositions();
    }

    // Переопределяется в наследниках (например NotepadWindow для мигания курсора)
    public void tick() {}

    // ============================================================
    // ПРОВЕРКИ ПОПАДАНИЯ КУРСОРА
    // ============================================================

    // Курсор над кнопкой заголовка
    private boolean isOverButton(int mx, int my, int bx, int by) {
        int size = MTCSizes.WINDOW_BTN_SIZE;
        return mx >= bx && mx <= bx + size
                && my >= by && my <= by + size;
    }

    // Курсор над заголовком окна
    private boolean isOverTitleBar(int mx, int my) {
        return mx >= x && mx <= x + width
                && my >= y && my <= y + MTCSizes.WINDOW_TITLE_H;
    }

    // Курсор над окном вообще
    public boolean isOverWindow(int mx, int my) {
        return mx >= x && mx <= x + width
                && my >= y && my <= y + height;
    }

    // ============================================================
    // ПЕРЕОПРЕДЕЛЯЕТСЯ В НАСЛЕДНИКАХ
    // ============================================================

    // Клик внутри содержимого окна
    protected boolean onContentClicked(int mouseX, int mouseY, int button) {
        return false;
    }

    // Нажатие клавиши — для окон с вводом текста
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return false;
    }

    // Ввод символа — для окон с вводом текста
    public boolean charTyped(char c, int modifiers) {
        return false;
    }

    // ============================================================
    // ГЕТТЕРЫ И СЕТТЕРЫ
    // ============================================================

    public boolean isClosed()    { return closed; }
    public boolean isMinimized() { return minimized; }
    public boolean isMaximized() { return maximized; }
    public boolean isFocused()   { return focused; }
    public String  getTitle()    { return title; }
    public int     getX()        { return x; }
    public int     getY()        { return y; }
    public int     getWidth()    { return width; }
    public int     getHeight()   { return height; }

    public void setFocused(boolean focused) {
        this.focused = focused;
    }

    // Y где начинается содержимое (под заголовком)
    public int getContentY() {
        return y + MTCSizes.WINDOW_TITLE_H + MTCSizes.WINDOW_BORDER;
    }

    // Высота области содержимого
    public int getContentHeight() {
        return height - MTCSizes.WINDOW_TITLE_H - MTCSizes.WINDOW_BORDER * 2;
    }

    // X где начинается содержимое
    public int getContentX() {
        return x + MTCSizes.WINDOW_BORDER;
    }

    // Ширина области содержимого
    public int getContentWidth() {
        return width - MTCSizes.WINDOW_BORDER * 2;
    }

    // ============================================================
    // СОХРАНЕНИЕ СОСТОЯНИЯ ОКНА (для сессий, переживающих рестарт)
    // ============================================================

    // Геттеры/сеттеры свёрнутости и максимизации для восстановления
    public void setMinimized(boolean v) { this.minimized = v; }
    public void setMaximizedRaw(boolean v) { this.maximized = v; }

    // Уникальный строковый тип окна — для воссоздания при загрузке.
    // Переопределяется в каждом наследнике (notepad/explorer/browser).
    public abstract String windowType();

    // Сохранить общую геометрию + состояние окна в NBT
    public CompoundTag saveWindow() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Type", windowType());
        tag.putInt("X", x);
        tag.putInt("Y", y);
        tag.putInt("W", width);
        tag.putInt("H", height);
        tag.putBoolean("Min", minimized);
        tag.putBoolean("Max", maximized);
        tag.putBoolean("Foc", focused);
        tag.putInt("SX", savedX);
        tag.putInt("SY", savedY);
        tag.putInt("SW", savedW);
        tag.putInt("SH", savedH);
        // Специфичное состояние приложения
        CompoundTag state = new CompoundTag();
        saveState(state);
        tag.put("State", state);
        return tag;
    }

    // Применить общую геометрию из NBT (вызывается после конструктора)
    public void applyWindowGeometry(CompoundTag tag) {
        this.x         = tag.getInt("X");
        this.y         = tag.getInt("Y");
        this.width     = tag.getInt("W");
        this.height    = tag.getInt("H");
        this.minimized = tag.getBoolean("Min");
        this.maximized = tag.getBoolean("Max");
        this.focused   = tag.getBoolean("Foc");
        this.savedX    = tag.getInt("SX");
        this.savedY    = tag.getInt("SY");
        this.savedW    = tag.getInt("SW");
        this.savedH    = tag.getInt("SH");
        updateButtonPositions();
    }

    // Переопределяется наследниками: сохранить своё состояние (текст, путь, вкладки)
    protected void saveState(CompoundTag tag) {}

    // Переопределяется наследниками: восстановить своё состояние
    public void loadState(CompoundTag tag) {}
}
