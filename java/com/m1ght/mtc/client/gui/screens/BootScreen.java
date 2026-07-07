// src/main/java/com/m1ght/mtc/client/gui/screens/BootScreen.java

package com.m1ght.mtc.client.gui.screens;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public class BootScreen extends Screen {

    // ============================================================
    // ФАЗЫ
    // ============================================================
    private static final int PHASE_BLACK    = 0;
    private static final int PHASE_LOGO     = 1;
    private static final int PHASE_BOOT_LOG = 2;
    private static final int PHASE_LOADING  = 3;
    private static final int PHASE_DONE     = 4;

    private int phase = PHASE_BLACK;
    private int timer = 0;

    // ============================================================
    // BOOT ЛОГИ
    // ============================================================
    private static class BootLine {
        final String text;
        final int delayAfter;

        BootLine(String text, int delayAfter) {
            this.text       = text;
            this.delayAfter = delayAfter;
        }
    }

    private final List<BootLine> bootLines = new ArrayList<>();
    private int visibleLines = 0;
    private int lineTimer    = 0;

    // ============================================================
    // СПИННЕР
    // ============================================================
    private int spinnerFrame = 0;
    private final String[] SPINNER_FRAMES = {"|", "/", "-", "\\"};

    // ============================================================
    // ЛОГО
    // ============================================================
    private static final int LOGO_FRAMES     = 8;
    private static final int LOGO_FRAME_SIZE = 64;
    private static final int TICKS_PER_FRAME = 4;

    private static final ResourceLocation[] LOGO_TEXTURES = new ResourceLocation[LOGO_FRAMES];

    static {
        for (int i = 0; i < LOGO_FRAMES; i++) {
            LOGO_TEXTURES[i] = new ResourceLocation("mtc",
                    "textures/gui/logo/logo_" + i + ".png");
        }
    }

    // ============================================================
    // ЦВЕТА
    // ============================================================
    private static final int COLOR_GREEN = 0xFF007A20;
    private static final int COLOR_BLACK = 0xFF000000;
    private static final int COLOR_DIM   = 0xFF007A20;

    private static final float TEXT_SCALE = 2.0f;

    // ============================================================
    // ДАННЫЕ
    // ============================================================
    private final String  username;
    private final boolean hasKeyboard;
    private final boolean hasMouse;

    // Позиция компьютера — передаётся дальше в LoginScreen
    private final BlockPos computerPos;

    // ============================================================
    // КОНСТРУКТОР
    // ============================================================
    public BootScreen(String username, boolean hasKeyboard,
                      boolean hasMouse, BlockPos computerPos) {
        super(Component.empty());
        this.username    = username;
        this.hasKeyboard = hasKeyboard;
        this.hasMouse    = hasMouse;
        this.computerPos = computerPos;
        buildBootLines();
    }

    // ============================================================
    // СТРОКИ ЗАГРУЗКИ
    // ============================================================
    private void buildBootLines() {
        bootLines.add(new BootLine("WallOS 89  [BUILD 1989.10.14]", 8));
        bootLines.add(new BootLine("", 4));

        bootLines.add(new BootLine("> system_wake", 15));
        bootLines.add(new BootLine("", 6));

        bootLines.add(new BootLine("[OK] BIOS check ........................ PASSED", 5));
        bootLines.add(new BootLine("[OK] CPU initialized ................... MTC-8086", 5));
        bootLines.add(new BootLine("[OK] CPU frequency ..................... 8.00 MHz", 5));
        bootLines.add(new BootLine("[OK] Memory check ...................... 640KB OK", 5));
        bootLines.add(new BootLine("[OK] Extended memory ................... 384KB OK", 40));

        bootLines.add(new BootLine("[OK] MTC HDD controller ............... READY", 5));
        bootLines.add(new BootLine("[OK] HDD-0 detected .................... MTC-HDD 20MB", 5));
        bootLines.add(new BootLine("[OK] Mounting filesystem ............... FAT16", 5));
        bootLines.add(new BootLine("[OK] Filesystem integrity .............. OK", 40));

        bootLines.add(new BootLine("> load_kernel WallOS/K", 10));
        bootLines.add(new BootLine("", 4));
        bootLines.add(new BootLine("[OK] Loading kernel .................... WallOS/K v1.2", 5));
        bootLines.add(new BootLine("[OK] Kernel modules .................... 12 loaded", 5));
        bootLines.add(new BootLine("[OK] System clock ...................... SYNCED", 5));
        bootLines.add(new BootLine("[OK] IRQ handlers ...................... INITIALIZED", 5));
        bootLines.add(new BootLine("[OK] Virtual memory .................... ENABLED", 40));

        bootLines.add(new BootLine("> init_devices", 10));
        bootLines.add(new BootLine("", 4));

        // Клавиатура
        if (hasKeyboard) {
            bootLines.add(new BootLine("[OK] MTC Keyboard ...................... CONNECTED", 5));
        } else {
            bootLines.add(new BootLine("[!!] MTC Keyboard ...................... NOT FOUND", 5));
        }

        // Мышь
        if (hasMouse) {
            bootLines.add(new BootLine("[OK] MTC Mouse ......................... CONNECTED", 5));
        } else {
            bootLines.add(new BootLine("[!!] MTC Mouse ......................... NOT FOUND", 5));
        }

        bootLines.add(new BootLine("[OK] MTC Monitor ....................... MTC-VGA", 5));
        bootLines.add(new BootLine("[OK] Video mode ........................ 640x480", 5));
        bootLines.add(new BootLine("[OK] Color depth ....................... 16-bit", 40));

        bootLines.add(new BootLine("> init_network", 10));
        bootLines.add(new BootLine("", 4));
        bootLines.add(new BootLine("[!!] Network interface ................. OFFLINE", 5));
        bootLines.add(new BootLine("[!!] WallNET connection ................ NO SIGNAL", 40));

        bootLines.add(new BootLine("> init_user_session", 10));
        bootLines.add(new BootLine("", 4));
        bootLines.add(new BootLine("[OK] User session ...................... " + username, 5));
        bootLines.add(new BootLine("[OK] User profile ...................... LOADED", 5));
        bootLines.add(new BootLine("[OK] Loading desktop ................... WallOS/UI", 5));
        bootLines.add(new BootLine("[OK] Desktop environment ............... READY", 15));
        bootLines.add(new BootLine("", 8));
        bootLines.add(new BootLine("> boot_complete", 30));
    }

    // ============================================================
    // TICK
    // ============================================================
    @Override
    public void tick() {
        timer++;

        switch (phase) {
            case PHASE_BLACK -> {
                if (timer >= 40) {
                    phase = PHASE_LOGO;
                    timer = 0;
                }
            }
            case PHASE_LOGO -> {
                if (timer >= 100) {
                    phase = PHASE_BOOT_LOG;
                    timer = 0;
                    visibleLines = 0;
                    lineTimer    = 0;
                }
            }
            case PHASE_BOOT_LOG -> {
                if (visibleLines < bootLines.size()) {
                    lineTimer++;
                    int delay = bootLines.get(visibleLines).delayAfter;
                    if (lineTimer >= delay) {
                        visibleLines++;
                        lineTimer = 0;
                    }
                } else {
                    lineTimer++;
                    if (lineTimer >= 20) {
                        phase = PHASE_LOADING;
                        timer = 0;
                    }
                }
            }
            case PHASE_LOADING -> {
                spinnerFrame = (timer / 5) % SPINNER_FRAMES.length;
                if (timer >= 60) {
                    phase = PHASE_DONE;
                }
            }
            case PHASE_DONE -> onBootComplete();
        }
    }

    // ============================================================
    // РЕНДЕР
    // ============================================================
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, COLOR_BLACK);

        switch (phase) {
            case PHASE_BLACK    -> { /* ничего */ }
            case PHASE_LOGO     -> renderLogo(graphics);
            case PHASE_BOOT_LOG -> renderBootLog(graphics);
            case PHASE_LOADING  -> renderLoading(graphics);
        }
    }

    private void renderLogo(GuiGraphics graphics) {
        int centerX = this.width / 2;
        int centerY = this.height / 2;

        int currentFrame = (timer / TICKS_PER_FRAME) % LOGO_FRAMES;

        float logoScale  = 3.0f;
        int displaySize  = (int)(LOGO_FRAME_SIZE * logoScale);

        graphics.pose().pushPose();
        graphics.pose().translate(
                centerX - displaySize / 2,
                centerY - displaySize / 2 - 30,
                0
        );
        graphics.pose().scale(logoScale, logoScale, 1.0f);

        graphics.blit(LOGO_TEXTURES[currentFrame],
                0, 0,
                0, 0,
                LOGO_FRAME_SIZE, LOGO_FRAME_SIZE,
                LOGO_FRAME_SIZE, LOGO_FRAME_SIZE
        );

        graphics.pose().popPose();

        graphics.pose().pushPose();
        graphics.pose().translate(centerX, centerY + displaySize / 2 - 20, 0);
        graphics.pose().scale(TEXT_SCALE, TEXT_SCALE, 1.0f);

        String line1 = "WallOS 89";
        int w1 = this.font.width(line1);
        graphics.drawString(this.font, line1, -w1 / 2, 0, COLOR_GREEN, false);

        String line2 = "[ MILITARY COMPUTING DIVISION ]";
        int w2 = this.font.width(line2);
        graphics.drawString(this.font, line2, -w2 / 2, 14, COLOR_GREEN, false);

        graphics.pose().popPose();
    }

    private void renderBootLog(GuiGraphics graphics) {
        float startX     = 16;
        float lineHeight = this.font.lineHeight * TEXT_SCALE + 2;

        int maxVisibleLines = (int)((this.height - 24) / lineHeight);
        int startLine       = Math.max(0, visibleLines - maxVisibleLines);

        for (int i = startLine; i < visibleLines && i < bootLines.size(); i++) {
            String line = bootLines.get(i).text;
            int screenLine = i - startLine;

            int color;
            if (line.startsWith(">")) {
                color = COLOR_GREEN;
            } else if (line.startsWith("[OK]")) {
                color = COLOR_GREEN;
            } else if (line.startsWith("[!!]")) {
                color = 0xFFFF4400;
            } else if (line.isEmpty()) {
                continue;
            } else {
                color = COLOR_DIM;
            }

            graphics.pose().pushPose();
            graphics.pose().translate(startX, 12 + screenLine * lineHeight, 0);
            graphics.pose().scale(TEXT_SCALE, TEXT_SCALE, 1.0f);
            graphics.drawString(this.font, line, 0, 0, color, false);
            graphics.pose().popPose();
        }

        if (visibleLines < bootLines.size()) {
            int cursorScreenLine = Math.min(visibleLines, maxVisibleLines);
            if ((lineTimer / 5) % 2 == 0) {
                graphics.pose().pushPose();
                graphics.pose().translate(startX, 12 + cursorScreenLine * lineHeight, 0);
                graphics.pose().scale(TEXT_SCALE, TEXT_SCALE, 1.0f);
                graphics.drawString(this.font, "_", 0, 0, COLOR_GREEN, false);
                graphics.pose().popPose();
            }
        }
    }

    private void renderLoading(GuiGraphics graphics) {
        int centerX = this.width / 2;
        int centerY = this.height / 2;

        graphics.pose().pushPose();
        graphics.pose().translate(centerX, centerY, 0);
        graphics.pose().scale(TEXT_SCALE, TEXT_SCALE, 1.0f);

        String spinner = SPINNER_FRAMES[spinnerFrame];
        int sw = this.font.width(spinner);
        graphics.drawString(this.font, spinner, -sw / 2, 0, COLOR_GREEN, false);

        String loadText = "Loading WallOS 89...";
        int lw = this.font.width(loadText);
        graphics.drawString(this.font, loadText, -lw / 2, 12, COLOR_DIM, false);

        graphics.pose().popPose();
    }

    // ============================================================
    // ЗАВЕРШЕНИЕ
    // ============================================================
    private void onBootComplete() {
        // Передаём computerPos дальше в LoginScreen
        Minecraft.getInstance().setScreen(
                new LoginScreen(hasKeyboard, hasMouse, computerPos)
        );
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // DELETE — пропустить bootscreen (ДЕБАГ)
        if (keyCode == 261) {
            Minecraft.getInstance().setScreen(
                    new LoginScreen(hasKeyboard, hasMouse, computerPos)
            );
            return true;
        }
        return false;
    }
}