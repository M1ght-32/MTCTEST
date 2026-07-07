// src/main/java/com/m1ght/mtc/client/gui/screens/DesktopScreen.java

package com.m1ght.mtc.client.gui.screens;

import com.m1ght.mtc.client.DesktopSessionCache;
import com.m1ght.mtc.client.GuiScaleManager;
import com.m1ght.mtc.client.gui.MTCColors;
import com.m1ght.mtc.client.gui.MTCSizes;
import com.m1ght.mtc.client.gui.desktop.*;
import com.m1ght.mtc.client.gui.windows.BaseWindow;
import com.m1ght.mtc.client.gui.windows.BrowserWindow;
import com.m1ght.mtc.client.gui.windows.ExplorerWindow;
import com.m1ght.mtc.client.internet.FileImporter;
import com.m1ght.mtc.client.gui.windows.NotepadWindow;
import com.m1ght.mtc.client.gui.windows.SaveAsDialog;
import com.m1ght.mtc.common.blockentities.ComputerBlockEntity;
import com.m1ght.mtc.common.filesystem.FileSystem;
import com.m1ght.mtc.common.filesystem.MFile;
import com.m1ght.mtc.common.network.MTCNetwork;
import com.m1ght.mtc.common.network.packets.PublishSitePacket;
import com.m1ght.mtc.common.network.packets.ReleaseComputerPacket;
import com.m1ght.mtc.common.network.packets.SyncDesktopStatePacket;
import com.m1ght.mtc.common.network.packets.SyncFileSystemPacket;
import com.m1ght.mtc.util.MTCConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class DesktopScreen extends Screen {

    // ============================================================
    // ДАННЫЕ
    // ============================================================

    private final String   username;
    private final boolean  hasKeyboard;
    private final boolean  hasMouse;
    private final BlockPos computerPos;

    // ============================================================
    // КОМПОНЕНТЫ
    // ============================================================

    private WindowManager windowManager;
    private Taskbar       taskbar;
    private IconGrid      iconGrid;
    private StartMenu     startMenu;
    private ContextMenu   contextMenu;

    // Построены ли компоненты (для идемпотентного init при сессионном открытии)
    private boolean initialized = false;

    // Режим наблюдателя: экран собран из общего состояния (не редактируется игроком).
    // Используется для рендера общего рабочего стола на мониторе у других игроков.
    private boolean observerMode = false;
    private CompoundTag observerState = null;

    // Принудительное виртуальное разрешение (для рендера в текстуру монитора).
    // На весь экран = false → используем реальный размер окна.
    private boolean forcedVirtual = false;

    public void setForcedVirtual(boolean v) { this.forcedVirtual = v; }

    // ============================================================
    // БУФЕР ОБМЕНА РАБОЧЕГО СТОЛА
    // ============================================================

    private MFile   clipboardFile       = null;
    private String  clipboardFolderPath = null;
    private boolean isClipboardCut      = false;

    // ============================================================
    // ГЛОБАЛЬНЫЙ DRAG & DROP
    // ============================================================

    // Файл который сейчас тащим с рабочего стола
    private MFile   globalDragFile       = null;
    private String  globalDragSourcePath = null;
    private boolean isGlobalDragging     = false;

    // Файл который тащим ИЗ проводника (для сброса на рабочий стол)
    private MFile   explorerDragFile       = null;
    private String  explorerDragSourcePath = null;
    private boolean isExplorerDragging     = false;

    // ============================================================
    // КОНСТРУКТОР
    // ============================================================

    public DesktopScreen(String username, boolean hasKeyboard,
                         boolean hasMouse, BlockPos computerPos) {
        super(Component.empty());
        this.username    = username;
        this.hasKeyboard = hasKeyboard;
        this.hasMouse    = hasMouse;
        this.computerPos = computerPos;
    }

    // ============================================================
    // ИНИЦИАЛИЗАЦИЯ
    // ============================================================

    @Override
    protected void init() {
        super.init();

        // Если экран открыт на весь экран — используем реальный размер окна
        // (заполняет весь экран). Если это фоновый рендер в текстуру монитора —
        // используем фиксированное виртуальное разрешение (для одинаковой картинки
        // на блоке независимо от окна игрока). Размер задаёт ScreenTextureManager
        // через setVirtualSize() перед своим init.
        if (forcedVirtual) {
            this.width  = com.m1ght.mtc.client.renderers.ScreenTextureManager.VIRTUAL_W;
            this.height = com.m1ght.mtc.client.renderers.ScreenTextureManager.VIRTUAL_H;
        }

        // Идемпотентность: компоненты строим один раз. При повторном init()
        // (ресайз окна или повторное открытие сессии) НЕ пересоздаём окна,
        // чтобы сохранить открытые приложения и их содержимое.
        if (initialized) {
            // Обновляем размеры у всех компонентов (иначе панель задач «зависает»
            // при смене режима окна Майна — оконный/полный экран)
            iconGrid.setScreenSize(width, height);
            taskbar.setScreenSize(width, height);
            windowManager.setScreenSize(width, height);
            startMenu.setScreenSize(width, height);
            contextMenu.setScreenSize(width, height);
            refreshFileIcons();
            return;
        }
        initialized = true;

        windowManager = new WindowManager(width, height);
        contextMenu   = new ContextMenu(width, height);

        taskbar = new Taskbar(width, height, new Taskbar.TaskbarListener() {
            @Override
            public void onStartMenuToggle() {}

            @Override
            public void onTaskbarWindowClick(BaseWindow window) {
                if (window.isMinimized()) {
                    windowManager.restoreWindow(window);
                } else if (window.isFocused()) {
                    windowManager.minimizeWindow(window);
                } else {
                    windowManager.focusWindow(window);
                }
            }
        });

        iconGrid = new IconGrid(
                type  -> openApplication(type),
                file  -> openFileInNotepad(file, FileSystem.FOLDER_DOCUMENTS),
                (file, mx, my) -> showFileContextMenu(file, mx, my)
        );

        // Передаём размеры экрана для правильного расчёта сетки
        iconGrid.setScreenSize(width, height);

        // Подключаем глобальный drag
        iconGrid.setGlobalDragListener(new IconGrid.GlobalDragListener() {
            @Override
            public void onFileDragStart(MFile file, String sourcePath) {
                globalDragFile       = file;
                globalDragSourcePath = sourcePath;
                isGlobalDragging     = true;
            }

            @Override
            public void onFileDragCancel() {
                // Сбрасываем если не попали в проводник
                // (проводник сбрасывает сам в mouseReleased)
            }
        });

        // Сохраняем ФС когда иконку переставили на столе (позиция в NBT)
        iconGrid.setPositionListener(this::onIconMoved);

        refreshFileIcons();

        startMenu = new StartMenu(width, height, type -> {
            switch (type) {
                case NOTEPAD     -> openNewNotepad();
                case MY_COMPUTER -> openExplorer();
                case BROWSER     -> openBrowser();
                case NEW_TXT     -> createTextFileTopLeft();
                case SHUTDOWN    -> shutdown();
            }
            taskbar.closeStartMenu();
        });

        // Восстанавливаем открытые окна из сохранённого состояния (рестарт/мультиплеер)
        restoreDesktopState();

        // Регистрируем сессию этого ПК (для повторного открытия и рендера на блоке)
        DesktopSessionCache.put(computerPos, this);
    }

    // ============================================================
    // TICK
    // ============================================================

    @Override
    public void tick() {
        super.tick();
        windowManager.tick();

        // Обновляем подсветку drop target у всех проводников
        updateDropTargets();

        // «Водитель» (тот, кто реально открыл ПК) периодически пушит состояние
        // на сервер, чтобы остальные игроки видели изменения в общем рабочем столе.
        if (!observerMode) {
            pushTimer++;
            if (pushTimer >= PUSH_INTERVAL) {
                pushTimer = 0;
                pushStateIfChanged();
            }
        }
    }

    // Интервал отправки состояния (тиков). 2 = ~10 раз/сек — плавно для наблюдателей,
    // при этом шлём только при реальных изменениях (см. pushStateIfChanged).
    private static final int PUSH_INTERVAL = 2;
    private int pushTimer = 0;
    private String lastPushedState = "";

    // Отправляет состояние рабочего стола на сервер, только если оно изменилось
    private void pushStateIfChanged() {
        CompoundTag state = buildDesktopState();
        String snapshot = state.toString();
        if (snapshot.equals(lastPushedState)) return; // ничего не поменялось
        lastPushedState = snapshot;
        MTCNetwork.CHANNEL.sendToServer(
                new SyncDesktopStatePacket(computerPos, state));
    }

    // Обновляем какой проводник является drop target
    private void updateDropTargets() {
        for (BaseWindow w : windowManager.getWindows()) {
            if (w instanceof ExplorerWindow explorer) {
                // Drop target — только если тащим файл
                explorer.setDropTarget(isGlobalDragging && !w.isMinimized());
            }
        }
    }

    // ============================================================
    // ФАЙЛОВАЯ СИСТЕМА
    // ============================================================

    private FileSystem getFileSystem() {
        if (Minecraft.getInstance().level == null) return new FileSystem();
        var be = Minecraft.getInstance().level.getBlockEntity(computerPos);
        if (be instanceof ComputerBlockEntity comp) {
            return comp.getFileSystem();
        }
        return new FileSystem();
    }

    private void saveFileSystem() {
        if (Minecraft.getInstance().level == null) return;
        var be = Minecraft.getInstance().level.getBlockEntity(computerPos);
        if (be instanceof ComputerBlockEntity comp) {
            CompoundTag fsNBT = comp.getFileSystem().toNBT();

            // Защита от потери данных: не шлём пакет, который превысит лимит
            // канала (иначе сервер получит обрезанные данные). Лучше честно
            // предупредить игрока, чем молча потерять файлы.
            int sizeBytes = fsNBT.toString().length();
            if (sizeBytes > MTCConstants.MAX_FILESYSTEM_BYTES) {
                Minecraft.getInstance().player.displayClientMessage(
                        Component.literal(
                                "§cДиск переполнен — последнее изменение не сохранено!"),
                        false);
                return;
            }

            MTCNetwork.CHANNEL.sendToServer(
                    new SyncFileSystemPacket(computerPos, fsNBT)
            );
        }
    }

    private void refreshFileIcons() {
        FileSystem fs = getFileSystem();
        if (fs == null) return;
        var folder = fs.getFolder(FileSystem.FOLDER_DOCUMENTS);
        if (folder == null) return;
        iconGrid.setFileIcons(folder.getFiles());
    }

    private void onFileSaved() {
        saveFileSystem();
        refreshFileIcons();
    }

    // ============================================================
    // ОТКРЫТИЕ ПРИЛОЖЕНИЙ
    // ============================================================

    private void openApplication(IconGrid.IconType type) {
        switch (type) {
            case NOTEPAD     -> openNewNotepad();
            case MY_COMPUTER -> openExplorer();
            case BROWSER     -> openBrowser();
        }
    }

    private void openBrowser() {
        windowManager.openWindow(buildBrowser());
    }

    // Создаёт окно браузера со всеми зависимостями (без открытия)
    private BrowserWindow buildBrowser() {
        return new BrowserWindow(
                width / 2 - 220, height / 2 - 160,
                440, 320,
                width, height,
                computerPos,
                getFileSystem(),
                this::saveFileSystem
        );
    }

    // Импорт файла с физического ПК игрока в текущую папку проводника
    private void importFromComputer(ExplorerWindow explorer) {
        // Диалог открывается в фоновом потоке, колбэк придёт в игровом потоке
        FileImporter.pickAndReadAsync(imported -> {
            if (imported == null) return; // отмена или ошибка чтения

            // .html импортируем как .site (это разметка для сайта)
            MFile.Extension ext = switch (imported.extension().toLowerCase()) {
                case ".site", ".html" -> MFile.Extension.SITE;
                default               -> MFile.Extension.TXT;
            };

            boolean ok = explorer.importFileContent(
                    imported.baseName(), ext, imported.content());

            if (ok) {
                saveFileSystem();
                refreshFileIcons();
            }
        });
    }

    // Публикация файла как сайта: спрашиваем адрес и шлём на сервер
    private void publishFileAsSite(MFile file) {
        SaveAsDialog dialog = new SaveAsDialog(width, height, address -> {
            String addr = MTCConstants.sanitizeAddress(address);
            if (addr.isEmpty()) return "Недопустимый адрес!";

            // Заголовок — имя файла без расширения, контент — тело файла
            MTCNetwork.CHANNEL.sendToServer(new PublishSitePacket(
                    computerPos, addr, file.getName(), file.getContent()));
            return null; // успех — диалог закроется
        });
        windowManager.openWindow(dialog);
    }

    private void openNewNotepad() {
        windowManager.openWindow(buildNotepad());
    }

    // Создаёт пустой блокнот со всеми зависимостями (без открытия)
    private NotepadWindow buildNotepad() {
        return new NotepadWindow(
                width / 2 - 150, height / 2 - 100,
                300, 200,
                width, height,
                getFileSystem(),
                this::onFileSaved,
                this::showSaveAsDialog
        );
    }

    // ============================================================
    // МГНОВЕННОЕ СОЗДАНИЕ ТЕКСТОВОГО ФАЙЛА НА СТОЛЕ
    // ============================================================

    // Создать .txt у точки (mx,my) — ближайшая свободная ячейка к курсору.
    // Используется из контекстного меню рабочего стола.
    private void createTextFileAt(int mx, int my) {
        int[] cell = iconGrid.reserveCellAt(mx, my);
        createTextFileInCell(cell[0], cell[1]);
    }

    // Создать .txt в ближайшей свободной ячейке от верхнего-левого угла.
    // Используется из меню Пуск.
    private void createTextFileTopLeft() {
        int[] cell = iconGrid.reserveCellTopLeft();
        createTextFileInCell(cell[0], cell[1]);
    }

    // Общая логика: создаём файл с автоименем в Documents и ставим на ячейку
    private void createTextFileInCell(int col, int row) {
        FileSystem fs     = getFileSystem();
        var        folder = fs.getFolder(FileSystem.FOLDER_DOCUMENTS);
        if (folder == null) return;

        // Подбираем уникальное имя как в Windows
        String base = "Новый текстовый документ";
        String name = base;
        int    count = 1;
        while (folder.hasFile(name + MFile.Extension.TXT.ext)) {
            name = base + " (" + count++ + ")";
        }

        MFile file = fs.createFile(
                FileSystem.FOLDER_DOCUMENTS, name, MFile.Extension.TXT);
        if (file != null) {
            file.setDeskPos(col, row);
            saveFileSystem();
            refreshFileIcons();
        }
    }

    private void openFileInNotepad(MFile file, String folderPath) {
        NotepadWindow notepad = new NotepadWindow(
                width / 2 - 150, height / 2 - 100,
                300, 200,
                width, height,
                getFileSystem(),
                file, folderPath,
                this::onFileSaved,
                this::showSaveAsDialog
        );
        windowManager.openWindow(notepad);
    }

    private void openExplorer() {
        windowManager.openWindow(buildExplorer());
    }

    // Создаёт окно проводника со всеми зависимостями (без открытия)
    private ExplorerWindow buildExplorer() {
        ExplorerWindow explorer = new ExplorerWindow(
                width / 2 - 200, height / 2 - 150,
                400, 300,
                width, height,
                getFileSystem(),
                (file, folderPath) -> openFileInNotepad(file, folderPath),
                () -> {
                    saveFileSystem();
                    refreshFileIcons();
                }
        );

        // Файл потащили из проводника — запоминаем для возможного сброса на стол
        explorer.setFileDragOutListener((file, sourcePath) -> {
            explorerDragFile       = file;
            explorerDragSourcePath = sourcePath;
            isExplorerDragging     = true;
        });

        // Публикация файла как сайта — спрашиваем адрес, шлём на сервер
        explorer.setPublishListener(this::publishFileAsSite);

        // Импорт файла с физического компьютера игрока
        explorer.setImportListener(() -> importFromComputer(explorer));

        return explorer;
    }

    // ============================================================
    // ДИАЛОГ СОХРАНЕНИЯ
    // ============================================================

    private void showSaveAsDialog(SaveAsDialog.SaveCallback callback) {
        SaveAsDialog dialog = new SaveAsDialog(width, height, name -> {
            String error = callback.trySave(name);
            if (error == null) refreshFileIcons();
            return error;
        });
        windowManager.openWindow(dialog);
    }

    // ============================================================
    // КОНТЕКСТНЫЕ МЕНЮ
    // ============================================================

    private void showDesktopContextMenu(int mouseX, int mouseY) {
        // Запоминаем где открыли меню — туда поставим новый файл
        final int menuX = mouseX;
        final int menuY = mouseY;

        contextMenu.clear()
                .addItem("Создать текстовый файл",
                        () -> createTextFileAt(menuX, menuY))
                .addItem("Открыть проводник",      () -> openExplorer())
                .addSeparator()
                .addItem("Вставить",
                        () -> pasteToDesktop(),
                        clipboardFile != null)
                .addSeparator()
                .addItem("Обновить", () -> refreshFileIcons());

        contextMenu.show(mouseX, mouseY);
    }

    private void showFileContextMenu(MFile file, int mouseX, int mouseY) {
        contextMenu.clear()
                .addItem("Открыть", () ->
                        openFileInNotepad(file, FileSystem.FOLDER_DOCUMENTS))
                .addSeparator()
                .addItem("Копировать", () -> {
                    clipboardFile       = file;
                    clipboardFolderPath = FileSystem.FOLDER_DOCUMENTS;
                    isClipboardCut      = false;
                })
                .addItem("Вырезать", () -> {
                    clipboardFile       = file;
                    clipboardFolderPath = FileSystem.FOLDER_DOCUMENTS;
                    isClipboardCut      = true;
                })
                .addSeparator()
                .addItem("Переименовать", () -> showRenameDialog(file))
                .addItem("Удалить", () -> {
                    getFileSystem().deleteFile(
                            FileSystem.FOLDER_DOCUMENTS
                                    + "/" + file.getFullName()
                    );
                    saveFileSystem();
                    refreshFileIcons();
                });

        contextMenu.show(mouseX, mouseY);
    }

    private void showRenameDialog(MFile file) {
        SaveAsDialog dialog = new SaveAsDialog(width, height, newName -> {
            var folder = getFileSystem()
                    .getFolder(FileSystem.FOLDER_DOCUMENTS);
            if (folder == null) return "Папка не найдена!";

            // Запрещаем недопустимые имена (символы / \ : * ? и т.п. ломают пути)
            if (!MFile.isValidName(newName)) {
                return "Недопустимое имя файла!";
            }

            String fullName = newName + MFile.Extension.TXT.ext;
            if (fullName.equalsIgnoreCase(file.getFullName())) return null;
            if (folder.hasFile(fullName)) {
                return "Файл \"" + fullName + "\" уже существует!";
            }

            file.setName(newName);
            saveFileSystem();
            refreshFileIcons();
            return null;
        });
        windowManager.openWindow(dialog);
    }

    // ============================================================
    // БУФЕР ОБМЕНА
    // ============================================================

    private void pasteToDesktop() {
        if (clipboardFile == null) return;

        FileSystem fs     = getFileSystem();
        var        folder = fs.getFolder(FileSystem.FOLDER_DOCUMENTS);
        if (folder == null) return;

        String name  = clipboardFile.getName();
        int    count = 1;
        while (folder.hasFile(name + clipboardFile.getExtension().ext)) {
            name = clipboardFile.getName() + " (копия " + count + ")";
            count++;
        }

        MFile copy = fs.createFile(
                FileSystem.FOLDER_DOCUMENTS, name,
                clipboardFile.getExtension());

        if (copy != null) {
            copy.setContent(clipboardFile.getContent());

            if (isClipboardCut && clipboardFolderPath != null) {
                fs.deleteFile(clipboardFolderPath
                        + "/" + clipboardFile.getFullName());
                clipboardFile  = null;
                isClipboardCut = false;
            }
        }

        saveFileSystem();
        refreshFileIcons();
    }

    // ============================================================
    // РЕНДЕР
    // ============================================================

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY,
                       float partialTick) {
        // 1. Фон
        renderDesktopBackground(graphics);

        // 2. Иконки
        iconGrid.render(graphics, font, mouseX, mouseY);

        // 3. Окна
        windowManager.render(graphics, font, mouseX, mouseY);

        // 4. Меню Пуск
        if (taskbar.isStartMenuOpen()) {
            startMenu.render(graphics, font, mouseX, mouseY);
        }

        // 5. Панель задач
        taskbar.render(graphics, font, mouseX, mouseY,
                windowManager.getWindows());

        // 6. Контекстное меню — поверх всего
        if (contextMenu.isVisible()) {
            contextMenu.render(graphics, font, mouseX, mouseY);
        }
    }

    private void renderDesktopBackground(GuiGraphics graphics) {
        graphics.fill(0, 0, width, height, MTCColors.DESKTOP_BG);
    }

    // ============================================================
    // ОБРАБОТКА СОБЫТИЙ
    // ============================================================

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (observerMode) return false; // наблюдательный экран не принимает ввод
        int mx = (int) mouseX;
        int my = (int) mouseY;

        // 1. Контекстное меню рабочего стола
        if (contextMenu.isVisible()) {
            contextMenu.mouseClicked(mouseX, mouseY, button);
            return true;
        }

        // 2. ПКМ
        if (button == 1) {
            if (my >= height - MTCSizes.TASKBAR_HEIGHT) return false;

            if (taskbar.isStartMenuOpen()) taskbar.closeStartMenu();

            // ПКМ по окну
            for (int i = windowManager.getWindows().size() - 1; i >= 0; i--) {
                BaseWindow w = windowManager.getWindows().get(i);
                if (!w.isMinimized() && !w.isClosed()
                        && w.isOverWindow(mx, my)) {
                    w.mouseClicked(mouseX, mouseY, button);
                    windowManager.focusWindow(w);
                    return true;
                }
            }

            // ПКМ по иконке или рабочему столу
            boolean hitIcon = iconGrid.mouseClicked(mouseX, mouseY, button);
            if (!hitIcon) showDesktopContextMenu(mx, my);
            return true;
        }

        // 3. ЛКМ

        // Меню Пуск
        if (taskbar.isStartMenuOpen()) {
            if (startMenu.mouseClicked(mouseX, mouseY, button)) return true;
            taskbar.closeStartMenu();
        }

        // Панель задач
        if (taskbar.mouseClicked(mouseX, mouseY, button,
                windowManager.getWindows())) {
            return true;
        }

        // Окна
        int windowsCountBefore = windowManager.getWindows().size();
        if (windowManager.mouseClicked(mouseX, mouseY, button)) {
            int windowsCountAfter = windowManager.getWindows().size();
            if (windowsCountAfter <= windowsCountBefore) {
                for (int i = windowManager.getWindows().size() - 1; i >= 0; i--) {
                    BaseWindow w = windowManager.getWindows().get(i);
                    if (!w.isMinimized() && !w.isClosed()
                            && w.isOverWindow(mx, my)) {
                        if (!w.isMinimized()) windowManager.focusWindow(w);
                        break;
                    }
                }
            }
            return true;
        }

        // Иконки
        if (iconGrid.mouseClicked(mouseX, mouseY, button)) return true;

        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY,
                                int button, double dragX, double dragY) {
        // Сначала окна
        if (windowManager.mouseDragged(mouseX, mouseY, button, dragX, dragY)) {
            return true;
        }

        // Потом иконки
        if (iconGrid.mouseDragged(mouseX, mouseY, button, dragX, dragY)) {
            return true;
        }

        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        int mx = (int) mouseX;
        int my = (int) mouseY;

        // Завершение глобального drag & drop
        if (isGlobalDragging && globalDragFile != null && button == 0) {
            boolean dropped = false;

            // Проверяем попали ли в проводник
            for (BaseWindow w : windowManager.getWindows()) {
                if (w instanceof ExplorerWindow explorer
                        && !w.isMinimized()
                        && !w.isClosed()
                        && w.isOverWindow(mx, my)) {

                    dropped = explorer.dropFile(
                            globalDragFile, globalDragSourcePath);

                    if (dropped) {
                        // Файл перемещён — обновляем рабочий стол
                        saveFileSystem();
                        refreshFileIcons();
                    }
                    break;
                }
            }

            // Сбрасываем состояние глобального drag
            isGlobalDragging    = false;
            globalDragFile      = null;
            globalDragSourcePath = null;

            // Убираем подсветку с проводников
            for (BaseWindow w : windowManager.getWindows()) {
                if (w instanceof ExplorerWindow explorer) {
                    explorer.setDropTarget(false);
                }
            }
        }

        // Завершение перетаскивания файла ИЗ проводника на рабочий стол
        if (isExplorerDragging && explorerDragFile != null && button == 0) {
            // Сброс засчитываем только если отпустили над рабочим столом,
            // а не над окном или панелью задач
            if (isOverDesktop(mx, my)) {
                moveFileToDesktop(explorerDragFile, explorerDragSourcePath, mx, my);
            }

            isExplorerDragging     = false;
            explorerDragFile       = null;
            explorerDragSourcePath = null;
        }

        // Передаём дальше
        if (windowManager.mouseReleased(mouseX, mouseY, button)) {
            // Окно перетащили/изменили размер — сразу пушим финальное состояние
            if (!observerMode) pushStateIfChanged();
            return true;
        }
        if (iconGrid.mouseReleased(mouseX, mouseY, button))       return true;

        return super.mouseReleased(mouseX, mouseY, button);
    }

    // Точка над «голым» рабочим столом (не над окном и не над панелью задач)
    private boolean isOverDesktop(int mx, int my) {
        if (my >= height - MTCSizes.TASKBAR_HEIGHT) return false;
        for (BaseWindow w : windowManager.getWindows()) {
            if (!w.isMinimized() && !w.isClosed() && w.isOverWindow(mx, my)) {
                return false;
            }
        }
        return true;
    }

    // Перемещает файл из папки проводника в Documents и ставит иконку
    // на ближайшую свободную ячейку к точке сброса
    private void moveFileToDesktop(MFile file, String sourcePath,
                                   int mx, int my) {
        // Файл уже в Documents — просто переставляем иконку
        FileSystem fs = getFileSystem();
        int[] cell = iconGrid.reserveCellAt(mx, my);

        if (FileSystem.FOLDER_DOCUMENTS.equals(sourcePath)) {
            file.setDeskPos(cell[0], cell[1]);
            saveFileSystem();
            refreshFileIcons();
            return;
        }

        // Иначе создаём копию в Documents и удаляем из источника
        MFile copy = fs.createFile(
                FileSystem.FOLDER_DOCUMENTS, file.getName(), file.getExtension());
        if (copy == null) {
            copy = fs.createFile(
                    FileSystem.FOLDER_DOCUMENTS,
                    file.getName() + " (копия)", file.getExtension());
        }
        if (copy != null) {
            copy.setContent(file.getContent());
            copy.setDeskPos(cell[0], cell[1]);
            fs.deleteFile(sourcePath + "/" + file.getFullName());
            saveFileSystem();
            refreshFileIcons();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (windowManager.mouseScrolled(mouseX, mouseY, delta)) return true;
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Сначала отдаём клавишу окну в фокусе (чтобы Esc снимал фокус
        // с поля ввода в окне, а не закрывал весь рабочий стол)
        if (windowManager.keyPressed(keyCode, scanCode, modifiers)) return true;

        // Esc по пустому рабочему столу — выход из ОС
        if (keyCode == 256) { onClose(); return true; }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        if (!hasKeyboard) return false;
        if (windowManager.charTyped(c, modifiers)) return true;
        return super.charTyped(c, modifiers);
    }

    // ============================================================
    // НАСТРОЙКИ
    // ============================================================

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return true;  }

    @Override
    public void onClose() {
        // Esc / закрытие экрана — НЕ завершает сессию: состояние рабочего стола
        // (окна, текст) сохраняется в кеше, и при повторном клике по монитору
        // мы вернёмся ровно сюда же.
        DesktopSessionCache.put(computerPos, this);
        // Сохраняем состояние на сервер — переживёт рестарт и работает в мультиплеере
        saveDesktopState();
        // Освобождаем компьютер для других игроков (снимаем «замок»)
        MTCNetwork.CHANNEL.sendToServer(new ReleaseComputerPacket(computerPos));
        // Возвращаем игроку его масштаб GUI
        GuiScaleManager.restore();
        Minecraft.getInstance().setScreen(null);
    }

    // Полное выключение компьютера — сбрасываем сессию (рабочий стол с нуля)
    public void shutdown() {
        DesktopSessionCache.remove(computerPos);
        // Убираем текстуру экрана и наблюдательную копию, чтобы рендер на блоке
        // сразу погас (иначе оставался бы стоп-кадр / панель задач)
        com.m1ght.mtc.client.renderers.ScreenTextureManager.remove(computerPos);
        com.m1ght.mtc.client.DesktopObserverCache.remove(computerPos);
        // Очищаем сохранённое состояние на сервере (сервер разошлёт пустое всем)
        MTCNetwork.CHANNEL.sendToServer(
                new SyncDesktopStatePacket(computerPos, new CompoundTag()));
        // Освобождаем компьютер
        MTCNetwork.CHANNEL.sendToServer(new ReleaseComputerPacket(computerPos));
        // Возвращаем игроку его масштаб GUI
        GuiScaleManager.restore();
        Minecraft.getInstance().setScreen(null);
    }

    // ============================================================
    // СОХРАНЕНИЕ / ВОССТАНОВЛЕНИЕ СОСТОЯНИЯ РАБОЧЕГО СТОЛА
    // ============================================================

    // Сериализует открытые окна и шлёт на сервер (хранится в ComputerBlockEntity)
    private void saveDesktopState() {
        if (observerMode) return; // наблюдатель ничего не сохраняет
        MTCNetwork.CHANNEL.sendToServer(
                new SyncDesktopStatePacket(computerPos, buildDesktopState()));
    }

    // Собирает NBT-снимок открытых окон рабочего стола
    private CompoundTag buildDesktopState() {
        CompoundTag state = new CompoundTag();
        ListTag windowsTag = new ListTag();
        for (BaseWindow w : windowManager.getWindows()) {
            if (w.isClosed()) continue;
            if (w.windowType().equals("dialog")) continue; // диалоги не сохраняем
            windowsTag.add(w.saveWindow());
        }
        state.put("Windows", windowsTag);
        // Позиции системных иконок (Мой компьютер/Блокнот/Браузер)
        state.putString("SysIcons", iconGrid.exportSystemPositions());
        return state;
    }

    // Иконку переставили — сохраняем и файлы (позиции), и состояние стола (сис-иконки)
    private void onIconMoved() {
        saveFileSystem();
        saveDesktopState();
    }

    // Помечает экран как наблюдательный и задаёт его состояние (общий стол).
    // Вызывается из DesktopObserverCache до init().
    public void setObserverState(CompoundTag state) {
        this.observerMode  = true;
        this.observerState = state;
    }

    // Применяет новое общее состояние к уже построенному наблюдательному экрану
    public void applyObserverState(CompoundTag state) {
        this.observerState = state;
        if (initialized) {
            windowManager.getWindows().clear();
            restoreFromState(state);
        }
    }

    // Восстанавливает окна из сохранённого состояния (вызывается из init один раз)
    private void restoreDesktopState() {
        CompoundTag state = getDesktopStateFromBE();
        restoreFromState(state);
    }

    // Общая логика: собрать окна из NBT-состояния
    private void restoreFromState(CompoundTag state) {
        if (state == null) return;

        // Восстанавливаем позиции системных иконок
        if (state.contains("SysIcons")) {
            iconGrid.importSystemPositions(state.getString("SysIcons"));
        }

        if (!state.contains("Windows")) return;

        ListTag windowsTag = state.getList("Windows", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < windowsTag.size(); i++) {
            CompoundTag wt = windowsTag.getCompound(i);
            String type = wt.getString("Type");

            BaseWindow window = switch (type) {
                case "notepad"  -> buildNotepad();
                case "explorer" -> buildExplorer();
                case "browser"  -> buildBrowser();
                default          -> null;
            };
            if (window == null) continue;

            window.applyWindowGeometry(wt);
            if (wt.contains("State")) {
                window.loadState(wt.getCompound("State"));
            }
            // Добавляем сохраняя порядок (z-order). Фокус снимаем со всех —
            // последнее окно в списке и так рисуется поверх.
            window.setFocused(false);
            windowManager.getWindows().add(window);
        }
        // Фокусируем верхнее окно, если что-то восстановилось
        java.util.List<BaseWindow> ws = windowManager.getWindows();
        if (!ws.isEmpty()) {
            ws.get(ws.size() - 1).setFocused(true);
        }
    }

    // Читает сохранённое состояние рабочего стола.
    // В режиме наблюдателя — из переданного общего состояния, иначе из BlockEntity.
    private CompoundTag getDesktopStateFromBE() {
        if (observerMode) return observerState;
        if (Minecraft.getInstance().level == null) return null;
        var be = Minecraft.getInstance().level.getBlockEntity(computerPos);
        if (be instanceof ComputerBlockEntity comp) {
            return comp.getDesktopState();
        }
        return null;
    }
}
