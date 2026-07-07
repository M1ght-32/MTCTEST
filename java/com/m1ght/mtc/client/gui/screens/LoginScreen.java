// src/main/java/com/m1ght/mtc/client/gui/screens/LoginScreen.java

package com.m1ght.mtc.client.gui.screens;

import com.m1ght.mtc.client.GuiScaleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;

@OnlyIn(Dist.CLIENT)
public class LoginScreen extends Screen {

    // ============================================================
    // ЦВЕТА И МАСШТАБ
    // ============================================================
    private static final int   COLOR_GREEN      = 0xFF007A20;
    private static final int   COLOR_BLACK      = 0xFF000000;
    private static final int   COLOR_ERROR      = 0xFFFF4400;
    private static final int   COLOR_BOX_BG     = 0xFF0A0A0A;
    private static final int   COLOR_BOX_BORDER = 0xFF007A20;
    private static final float TEXT_SCALE       = 1.5f;

    // ============================================================
    // ТЕКСТУРЫ
    // ============================================================
    private static final ResourceLocation LOGO = new ResourceLocation(
            "mtc", "textures/gui/wallos_logo.png");
    private static final ResourceLocation EYE_OPEN = new ResourceLocation(
            "mtc", "textures/gui/eye_open.png");
    private static final ResourceLocation EYE_CLOSED = new ResourceLocation(
            "mtc", "textures/gui/eye_closed.png");

    // ============================================================
    // РАЗМЕРЫ
    // ============================================================
    private static final int   LOGO_W          = 26;
    private static final int   LOGO_H          = 43;
    private static final float LOGO_SCALE      = 2.5f;
    private static final int   LOGO_DRAW_W     = (int)(LOGO_W * LOGO_SCALE);
    private static final int   LOGO_DRAW_H     = (int)(LOGO_H * LOGO_SCALE);

    private static final int GAP_LOGO_TITLE    = 6;
    private static final int GAP_TITLE_PANEL   = 10;
    private static final int TITLE_H           = (int)(9 * TEXT_SCALE);
    private static final int PANEL_W           = 260;
    private static final int PANEL_H           = 120;
    private static final int EYE_SIZE          = 16;
    private static final int VERTICAL_OFFSET   = 30;

    private static final int TOTAL_H =
            LOGO_DRAW_H + GAP_LOGO_TITLE + TITLE_H + GAP_TITLE_PANEL + PANEL_H;

    // ============================================================
    // СОСТОЯНИЕ
    // ============================================================
    private final StringBuilder loginValue    = new StringBuilder();
    private final StringBuilder passwordValue = new StringBuilder();

    private int     activeField   = -1;
    private String  errorMessage  = "";
    private int     errorTimer    = 0;
    private boolean isFirstLogin;
    private int     cursorTimer   = 0;
    private boolean showPassword  = false;

    private int eyeX = 0;
    private int eyeY = 0;

    // ============================================================
    // ДАННЫЕ ПЕРИФЕРИИ И КОМПЬЮТЕРА
    // ============================================================
    private final boolean  hasKeyboard;
    private final boolean  hasMouse;

    // Позиция компьютера — передаётся дальше в DesktopScreen
    private final BlockPos computerPos;

    // ============================================================
    // КОНСТРУКТОР
    // ============================================================
    public LoginScreen(boolean hasKeyboard, boolean hasMouse, BlockPos computerPos) {
        super(Component.empty());
        this.hasKeyboard = hasKeyboard;
        this.hasMouse    = hasMouse;
        this.computerPos = computerPos;
        // Первый вход, если у ЭТОГО компьютера ещё не настроен пароль
        isFirstLogin     = !isAccountSetup();
    }

    // Пароль на этом компьютере ещё не задан?
    private boolean isAccountSetup() {
        var be = getComputer();
        return be != null && be.isAccountSetup();
    }

    // Получить BlockEntity компьютера (клиентская копия синхронизирована с сервером)
    @Nullable
    private com.m1ght.mtc.common.blockentities.ComputerBlockEntity getComputer() {
        if (Minecraft.getInstance().level == null) return null;
        var be = Minecraft.getInstance().level.getBlockEntity(computerPos);
        return be instanceof com.m1ght.mtc.common.blockentities.ComputerBlockEntity comp
                ? comp : null;
    }

    // ============================================================
    // ИНИЦИАЛИЗАЦИЯ
    // ============================================================
    @Override
    protected void init() {
        super.init();
        // Принудительно активируем поле логина
        activeField = 0;
    }

    // ============================================================
    // TICK
    // ============================================================
    @Override
    public void tick() {
        cursorTimer++;
        if (cursorTimer > 40) cursorTimer = 0;

        if (errorTimer > 0) {
            errorTimer--;
        } else {
            errorMessage = "";
        }
    }

    // ============================================================
    // РЕНДЕР
    // ============================================================
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int centerX     = this.width / 2;
        int blockStartY = (this.height - TOTAL_H) / 2 - VERTICAL_OFFSET;

        // Чёрный фон
        graphics.fill(0, 0, this.width, this.height, COLOR_BLACK);

        // Лого
        renderLogo(graphics, centerX, blockStartY);

        // Заголовок
        int titleY = blockStartY + LOGO_DRAW_H + GAP_LOGO_TITLE;
        renderTitleText(graphics, centerX, titleY);

        // Панель
        int panelY = titleY + TITLE_H + GAP_TITLE_PANEL;
        renderPanel(graphics, centerX, panelY, mouseX, mouseY);

        // Ошибка
        if (!errorMessage.isEmpty()) {
            int ew = this.font.width(errorMessage);
            graphics.drawString(this.font, errorMessage,
                    centerX - ew / 2,
                    panelY + PANEL_H + 8,
                    COLOR_ERROR, false);
        }

        // Предупреждения о периферии
        renderNoPeripheralWarning(graphics, centerX, panelY);
    }

    // ============================================================
    // ЛОГО
    // ============================================================
    private void renderLogo(GuiGraphics graphics, int centerX, int startY) {
        graphics.pose().pushPose();
        graphics.pose().translate(centerX - LOGO_DRAW_W / 2.0, startY, 0);
        graphics.pose().scale(LOGO_SCALE, LOGO_SCALE, 1.0f);

        graphics.blit(LOGO,
                0, 0,
                0f, 0f,
                LOGO_W, LOGO_H,
                LOGO_W, LOGO_H);

        graphics.pose().popPose();
    }

    // ============================================================
    // ЗАГОЛОВОК
    // ============================================================
    private void renderTitleText(GuiGraphics graphics, int centerX, int y) {
        graphics.pose().pushPose();
        graphics.pose().translate(centerX, y, 0);
        graphics.pose().scale(TEXT_SCALE, TEXT_SCALE, 1.0f);

        String title = "WallOS 89";
        int tw = this.font.width(title);
        graphics.drawString(this.font, title, -tw / 2, 0, COLOR_GREEN, false);

        graphics.pose().popPose();
    }

    // ============================================================
    // ПАНЕЛЬ
    // ============================================================
    private void renderPanel(GuiGraphics graphics, int centerX,
                             int panelY, int mouseX, int mouseY) {
        int panelX = centerX - PANEL_W / 2;
        int fieldX = panelX + 10;
        int fieldW = PANEL_W - 20;
        int fieldH = 20;

        // Фон и рамка панели
        graphics.fill(panelX, panelY,
                panelX + PANEL_W, panelY + PANEL_H, COLOR_BOX_BG);
        graphics.fill(panelX, panelY,
                panelX + PANEL_W, panelY + 1, COLOR_BOX_BORDER);
        graphics.fill(panelX, panelY + PANEL_H - 1,
                panelX + PANEL_W, panelY + PANEL_H, COLOR_BOX_BORDER);
        graphics.fill(panelX, panelY,
                panelX + 1, panelY + PANEL_H, COLOR_BOX_BORDER);
        graphics.fill(panelX + PANEL_W - 1, panelY,
                panelX + PANEL_W, panelY + PANEL_H, COLOR_BOX_BORDER);

        // --- ЛОГИН ---
        int loginLabelY = panelY + 10;
        int loginFieldY = loginLabelY + 14;

        graphics.drawString(this.font, "LOGIN:",
                fieldX, loginLabelY, COLOR_GREEN, false);

        boolean loginActive = activeField == 0;
        graphics.fill(fieldX, loginFieldY,
                fieldX + fieldW, loginFieldY + fieldH,
                loginActive ? COLOR_BOX_BORDER : COLOR_GREEN);
        graphics.fill(fieldX + 1, loginFieldY + 1,
                fieldX + fieldW - 1, loginFieldY + fieldH - 1,
                COLOR_BOX_BG);

        graphics.pose().pushPose();
        graphics.pose().translate(fieldX + 4, loginFieldY + 3, 0);
        graphics.pose().scale(TEXT_SCALE, TEXT_SCALE, 1.0f);
        graphics.drawString(this.font, loginValue.toString(),
                0, 0, COLOR_GREEN, false);
        graphics.pose().popPose();

        if (loginActive && cursorTimer < 20 && hasKeyboard) {
            graphics.pose().pushPose();
            graphics.pose().translate(fieldX + 4, loginFieldY + 3, 0);
            graphics.pose().scale(TEXT_SCALE, TEXT_SCALE, 1.0f);
            graphics.drawString(this.font, "_",
                    this.font.width(loginValue.toString()), 0, COLOR_GREEN, false);
            graphics.pose().popPose();
        }

        // --- ПАРОЛЬ ---
        int passLabelY = loginFieldY + fieldH + 10;
        int passFieldY = passLabelY + 14;

        graphics.drawString(this.font, "PASSWORD:",
                fieldX, passLabelY, COLOR_GREEN, false);

        boolean passActive = activeField == 1;
        graphics.fill(fieldX, passFieldY,
                fieldX + fieldW, passFieldY + fieldH,
                passActive ? COLOR_BOX_BORDER : COLOR_GREEN);
        graphics.fill(fieldX + 1, passFieldY + 1,
                fieldX + fieldW - 1, passFieldY + fieldH - 1,
                COLOR_BOX_BG);

        String passText = showPassword
                ? passwordValue.toString()
                : "*".repeat(passwordValue.length());

        graphics.pose().pushPose();
        graphics.pose().translate(fieldX + 4, passFieldY + 3, 0);
        graphics.pose().scale(TEXT_SCALE, TEXT_SCALE, 1.0f);
        graphics.drawString(this.font, passText, 0, 0, COLOR_GREEN, false);
        graphics.pose().popPose();

        if (passActive && cursorTimer < 20 && hasKeyboard) {
            graphics.pose().pushPose();
            graphics.pose().translate(fieldX + 4, passFieldY + 3, 0);
            graphics.pose().scale(TEXT_SCALE, TEXT_SCALE, 1.0f);
            graphics.drawString(this.font, "_",
                    this.font.width(passText), 0, COLOR_GREEN, false);
            graphics.pose().popPose();
        }

        // --- КНОПКА ГЛАЗА ---
        eyeX = fieldX + fieldW - EYE_SIZE - 1;
        eyeY = passFieldY + (fieldH - EYE_SIZE) / 2;

        boolean eyeHovered = hasMouse
                && mouseX >= eyeX && mouseX <= eyeX + EYE_SIZE
                && mouseY >= eyeY && mouseY <= eyeY + EYE_SIZE;

        if (eyeHovered) {
            graphics.fill(eyeX - 1, eyeY - 1,
                    eyeX + EYE_SIZE + 1, eyeY + EYE_SIZE + 1,
                    0x33007A20);
        }

        ResourceLocation eyeTexture = showPassword ? EYE_OPEN : EYE_CLOSED;
        graphics.blit(eyeTexture,
                eyeX, eyeY,
                0f, 0f,
                EYE_SIZE, EYE_SIZE,
                EYE_SIZE, EYE_SIZE);
    }

    // ============================================================
    // ПРЕДУПРЕЖДЕНИЯ О ПЕРИФЕРИИ
    // ============================================================
    private void renderNoPeripheralWarning(GuiGraphics graphics,
                                           int centerX, int panelY) {
        int y = panelY + PANEL_H + 20;

        if (!hasKeyboard) {
            String msg = "[ NO KEYBOARD CONNECTED ]";
            int w = this.font.width(msg);
            graphics.drawString(this.font, msg,
                    centerX - w / 2, y, COLOR_ERROR, false);
            y += 12;
        }

        if (!hasMouse) {
            String msg = "[ NO MOUSE CONNECTED ]";
            int w = this.font.width(msg);
            graphics.drawString(this.font, msg,
                    centerX - w / 2, y, COLOR_ERROR, false);
        }
    }

    // ============================================================
    // КЛАВИШИ
    // ============================================================
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // ESC всегда работает
        if (keyCode == 256) {
            this.onClose();
            return true;
        }

        // Без клавиатуры — ничего больше не работает
        if (!hasKeyboard) return false;
        if (activeField == -1) return false;

        if (keyCode == 258) { // TAB
            activeField = (activeField == 0) ? 1 : 0;
            cursorTimer = 0;
            return true;
        }

        if (keyCode == 257 || keyCode == 335) { // ENTER
            handleLogin();
            return true;
        }

        if (keyCode == 259) { // BACKSPACE
            if (activeField == 0 && loginValue.length() > 0) {
                loginValue.deleteCharAt(loginValue.length() - 1);
            } else if (activeField == 1 && passwordValue.length() > 0) {
                passwordValue.deleteCharAt(passwordValue.length() - 1);
            }
            cursorTimer = 0;
            return true;
        }

        return false;
    }

    // ============================================================
    // ВВОД СИМВОЛОВ
    // ============================================================
    @Override
    public boolean charTyped(char c, int modifiers) {
        if (!hasKeyboard) return false;
        if (activeField == -1) return false;

        if (activeField == 0 && loginValue.length() < 20) {
            loginValue.append(c);
            return true;
        } else if (activeField == 1 && passwordValue.length() < 30) {
            passwordValue.append(c);
            return true;
        }

        return false;
    }

    // ============================================================
    // КЛИК МЫШЬЮ
    // ============================================================
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!hasMouse) return false;

        int centerX     = this.width / 2;
        int blockStartY = (this.height - TOTAL_H) / 2 - VERTICAL_OFFSET;
        int titleY      = blockStartY + LOGO_DRAW_H + GAP_LOGO_TITLE;
        int panelY      = titleY + TITLE_H + GAP_TITLE_PANEL;
        int panelX      = centerX - PANEL_W / 2;
        int fieldX      = panelX + 10;
        int fieldW      = PANEL_W - 20;
        int fieldH      = 20;

        int loginLabelY = panelY + 10;
        int loginFieldY = loginLabelY + 14;
        int passLabelY  = loginFieldY + fieldH + 10;
        int passFieldY  = passLabelY + 14;

        // Клик на глаз
        if (mouseX >= eyeX && mouseX <= eyeX + EYE_SIZE
                && mouseY >= eyeY && mouseY <= eyeY + EYE_SIZE) {
            showPassword = !showPassword;
            return true;
        }

        // Клик на поле логина
        if (mouseX >= fieldX && mouseX <= fieldX + fieldW
                && mouseY >= loginFieldY && mouseY <= loginFieldY + fieldH) {
            activeField = 0;
            cursorTimer = 0;
            return true;
        }

        // Клик на поле пароля
        if (mouseX >= fieldX && mouseX <= fieldX + fieldW
                && mouseY >= passFieldY && mouseY <= passFieldY + fieldH) {
            activeField = 1;
            cursorTimer = 0;
            return true;
        }

        activeField = 0;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    // ============================================================
    // ЛОГИКА ВХОДА
    // ============================================================
    private void handleLogin() {
        String login    = loginValue.toString().trim();
        String password = passwordValue.toString();

        if (login.isEmpty()) {
            showError("Login cannot be empty!");
            return;
        }
        if (password.isEmpty()) {
            showError("Password cannot be empty!");
            return;
        }

        var comp = getComputer();
        if (comp == null) {
            showError("Computer not found!");
            return;
        }

        if (!comp.isAccountSetup()) {
            // Первичная настройка: задаём логин/пароль ИМЕННО этого компьютера
            if (password.length() < 4) {
                showError("Password must be at least 4 characters!");
                return;
            }
            // Отправляем на сервер (authoritative). Локально сразу входим.
            com.m1ght.mtc.common.network.MTCNetwork.CHANNEL.sendToServer(
                    new com.m1ght.mtc.common.network.packets.SetupAccountPacket(
                            computerPos, login, password));
            openDesktop(login);
        } else {
            // Проверяем логин/пароль этого компьютера
            if (comp.checkAccount(login, password)) {
                openDesktop(login);
            } else {
                showError("Invalid login or password!");
                passwordValue.setLength(0);
            }
        }
    }

    private void showError(String message) {
        errorMessage = message;
        errorTimer   = 60;
    }

    // Открываем DesktopScreen — передаём computerPos
    private void openDesktop(String username) {
        Minecraft.getInstance().setScreen(
                new DesktopScreen(username, hasKeyboard, hasMouse, computerPos)
        );
    }

    // ============================================================
    // НАСТРОЙКИ ЭКРАНА
    // ============================================================
    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public boolean shouldCloseOnEsc() { return true; }

    @Override
    public void onClose() {
        // Вернуть масштаб GUI игроку (форсили при открытии компьютера)
        GuiScaleManager.restore();
        Minecraft.getInstance().setScreen(null);
    }
}
