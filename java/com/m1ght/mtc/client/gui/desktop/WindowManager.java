// src/main/java/com/m1ght/mtc/client/gui/desktop/WindowManager.java

package com.m1ght.mtc.client.gui.desktop;

import com.m1ght.mtc.client.gui.windows.BaseWindow;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public class WindowManager {

    // ============================================================
    // СПИСОК ОКОН
    // ============================================================

    // Все открытые окна. Последнее в списке — поверх всех
    private final List<BaseWindow> windows = new ArrayList<>();

    // Размеры экрана
    private final int screenW;
    private final int screenH;

    // ============================================================
    // КОНСТРУКТОР
    // ============================================================

    public WindowManager(int screenW, int screenH) {
        this.screenW = screenW;
        this.screenH = screenH;
    }

    // ============================================================
    // УПРАВЛЕНИЕ ОКНАМИ
    // ============================================================

    // Открыть новое окно и поставить в фокус
    public void openWindow(BaseWindow window) {
        windows.add(window);
        // Убеждаемся что окно не свёрнуто
        window.restore();
        // Ставим в фокус
        focusWindow(window);
    }

    // Поставить окно в фокус — только меняем z-order и фокус
    // НЕ восстанавливает свёрнутые окна!
    public void focusWindow(BaseWindow window) {

        // Убираем фокус со всех
        for (BaseWindow w : windows) {
            w.setFocused(false);
        }

        // Ставим поверх и в фокус
        windows.remove(window);
        windows.add(window);
        window.setFocused(true);

    }

    // Свернуть окно
    public void minimizeWindow(BaseWindow window) {
        window.minimize();

        // Фокусируем следующее не свёрнутое окно если есть
        for (int i = windows.size() - 1; i >= 0; i--) {
            BaseWindow w = windows.get(i);
            if (w != window && !w.isMinimized() && !w.isClosed()) {
                focusWindow(w);
                return;
            }
        }

    }

    // Восстановить свёрнутое окно
    public void restoreWindow(BaseWindow window) {
        window.restore();
        focusWindow(window);
    }

    // Тик всех открытых окон — вызывается каждый игровой тик
    public void tick() {
        for (BaseWindow window : windows) {
            if (!window.isClosed() && !window.isMinimized()) {
                window.tick();
            }
        }
    }

    // Закрыть окно
    public void closeWindow(BaseWindow window) {
        window.close();
        windows.remove(window);

        // Фокусируем следующее не свёрнутое окно
        for (int i = windows.size() - 1; i >= 0; i--) {
            BaseWindow w = windows.get(i);
            if (!w.isMinimized() && !w.isClosed()) {
                focusWindow(w);
                return;
            }
        }
    }

    // Удалить закрытые окна из списка
    private void removeClosedWindows() {
        windows.removeIf(BaseWindow::isClosed);
    }

    // ============================================================
    // РЕНДЕР
    // ============================================================

    // Рисуем все окна снизу вверх
    public void render(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        removeClosedWindows();
        for (BaseWindow window : windows) {
            window.render(graphics, font, mouseX, mouseY);
        }
    }

    // ============================================================
    // ОБРАБОТКА СОБЫТИЙ
    // ============================================================

    // Клик мыши — передаём окну поверх всех первым
    // НЕ вызываем focusWindow автоматически — это делает DesktopScreen
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (int i = windows.size() - 1; i >= 0; i--) {
            BaseWindow window = windows.get(i);
            if (window.isMinimized() || window.isClosed()) continue;

            if (window.mouseClicked(mouseX, mouseY, button)) {
                // НЕ вызываем focusWindow здесь!
                // DesktopScreen сам решает какое окно фокусировать
                return true;
            }
        }
        return false;
    }

    // Перетаскивание
    public boolean mouseDragged(double mouseX, double mouseY,
                                int button, double dragX, double dragY) {
        for (int i = windows.size() - 1; i >= 0; i--) {
            BaseWindow window = windows.get(i);
            if (window.mouseDragged(mouseX, mouseY, button, dragX, dragY)) {
                return true;
            }
        }
        return false;
    }

    // Отпустили кнопку мыши
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        for (int i = windows.size() - 1; i >= 0; i--) {
            BaseWindow window = windows.get(i);
            if (window.mouseReleased(mouseX, mouseY, button)) {
                return true;
            }
        }
        return false;
    }

    // Колёсико мыши — передаём окну поверх всех
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        for (int i = windows.size() - 1; i >= 0; i--) {
            BaseWindow window = windows.get(i);
            if (window.isMinimized() || window.isClosed()) continue;
            if (window.mouseScrolled(mouseX, mouseY, delta)) return true;
        }
        return false;
    }

    // Нажатие клавиши — передаём окну в фокусе
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        for (int i = windows.size() - 1; i >= 0; i--) {
            BaseWindow w = windows.get(i);
            if (w.isFocused() && !w.isMinimized() && !w.isClosed()) {
                return w.keyPressed(keyCode, scanCode, modifiers);
            }
        }
        return false;
    }

    // Ввод символа — передаём окну в фокусе
    public boolean charTyped(char c, int modifiers) {
        for (int i = windows.size() - 1; i >= 0; i--) {
            BaseWindow w = windows.get(i);
            if (w.isFocused() && !w.isMinimized() && !w.isClosed()) {
                return w.charTyped(c, modifiers);
            }
        }
        return false;
    }

    // ============================================================
    // ГЕТТЕРЫ
    // ============================================================

    public List<BaseWindow> getWindows()  { return windows; }
    public boolean hasOpenWindows()       { return !windows.isEmpty(); }
}
