// src/main/java/com/m1ght/mtc/client/gui/windows/BrowserWindow.java

package com.m1ght.mtc.client.gui.windows;

import com.m1ght.mtc.client.gui.MTCColors;
import com.m1ght.mtc.client.internet.BrowserInbox;
import com.m1ght.mtc.client.internet.SiteRenderer;
import com.m1ght.mtc.common.filesystem.FileSystem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import com.m1ght.mtc.common.filesystem.MFile;
import com.m1ght.mtc.common.filesystem.MFolder;
import com.m1ght.mtc.common.network.MTCNetwork;
import com.m1ght.mtc.common.network.packets.RequestSitePacket;
import com.m1ght.mtc.common.network.packets.SearchSitesPacket;
import com.m1ght.mtc.server.data.InternetSystem;
import com.m1ght.mtc.util.MTCConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

/**
 * Браузер внутреннего интернета в стиле Chrome.
 *
 * Возможности: вкладки, закладки, домашняя страница с поиском по центру,
 * поиск сайтов по ключевым словам, навигация по ссылкам и истории.
 *
 * Бренд (название/иконки) пока заглушка — на технику не влияет.
 */
@OnlyIn(Dist.CLIENT)
public class BrowserWindow extends BaseWindow
        implements BrowserInbox.SiteListener {

    private static final String BRAND_NAME    = "Браузер";
    private static final String HOME_ADDRESS  = "home"; // спец-адрес домашней

    // ============================================================
    // РАЗМЕРЫ
    // ============================================================

    private static final int TAB_BAR_H    = 18;
    private static final int NAV_BAR_H    = 20;
    private static final int BOOKMARK_H   = 16;
    private static final int ADDR_H       = 16;
    private static final int NAV_BTN_W    = 18;
    private static final int SCROLLBAR_W  = 8;
    private static final int STATUS_BAR_H = 12;
    private static final int LINE_HEIGHT  = 10;
    private static final int HEADING_HEIGHT = 14;
    private static final int PAGE_PADDING = 6;
    private static final int SCROLL_SPEED = 3;
    private static final int TAB_W        = 90;

    // ============================================================
    // ЦВЕТА (близко к Chrome)
    // ============================================================

    private static final int COLOR_CHROME_BG   = 0xFFDEE1E6; // панель
    private static final int COLOR_TAB_ACTIVE   = 0xFFFFFFFF;
    private static final int COLOR_TAB_INACTIVE = 0xFFC8CDD3;
    private static final int COLOR_PAGE_BG      = 0xFFFFFFFF;
    private static final int COLOR_ADDR_BG      = 0xFFF1F3F4;
    private static final int COLOR_LINK         = 0xFF1A0DAB; // как поисковая ссылка
    private static final int COLOR_LINK_HOVER   = 0xFF1A73E8;
    private static final int COLOR_SNIPPET      = 0xFF4D5156;
    private static final int COLOR_HINT         = 0xFF70757A;

    // ============================================================
    // СЕТЬ / ФС
    // ============================================================

    private final BlockPos   computerPos;
    private final FileSystem fileSystem;
    private final Runnable   onSave;   // сохранить ФС (для закладок)

    // ============================================================
    // ВКЛАДКИ
    // ============================================================

    private enum PageState { HOME, LOADING, LOADED, NOT_FOUND, SEARCH }

    // Одна вкладка
    private static class Tab {
        String    address   = HOME_ADDRESS;
        String    title     = "Новая вкладка";
        PageState state     = PageState.HOME;
        String    content   = "";
        int       scroll    = 0;
        final List<String> history = new ArrayList<>();
        List<SiteRenderer.RenderedLine> lines = new ArrayList<>();
        List<InternetSystem.SearchHit>  results = new ArrayList<>();
        String searchQuery = "";
    }

    private final List<Tab> tabs = new ArrayList<>();
    private int activeTab = 0;

    // ============================================================
    // ЗАКЛАДКИ
    // ============================================================

    // Закладка: адрес + подпись
    private record Bookmark(String address, String title) {}
    private final List<Bookmark> bookmarks = new ArrayList<>();

    // ============================================================
    // ВВОД В АДРЕСНОЙ СТРОКЕ
    // ============================================================

    private final StringBuilder addressInput = new StringBuilder();
    private boolean addressFocused = false;
    private int     cursorTimer    = 0;

    // Поле поиска на домашней странице
    private final StringBuilder homeSearchInput = new StringBuilder();
    private boolean homeSearchFocused = false;

    private final SiteRenderer renderer = new SiteRenderer();
    private int cachedMaxScroll = 0;
    private int cachedTotalRows = 0;

    // ============================================================
    // КОНСТРУКТОР
    // ============================================================

    public BrowserWindow(int x, int y, int width, int height,
                         int screenW, int screenH,
                         BlockPos computerPos,
                         FileSystem fileSystem, Runnable onSave) {
        super(BRAND_NAME, x, y, width, height, screenW, screenH);
        this.computerPos = computerPos;
        this.fileSystem  = fileSystem;
        this.onSave      = onSave;

        BrowserInbox.setListener(this);
        loadBookmarks();

        // Первая вкладка — домашняя
        tabs.add(new Tab());
    }

    private Tab tab() { return tabs.get(activeTab); }

    // ============================================================
    // СОХРАНЕНИЕ СОСТОЯНИЯ (сессия через рестарт)
    // ============================================================

    @Override
    public String windowType() { return "browser"; }

    @Override
    protected void saveState(CompoundTag tag) {
        ListTag tabsTag = new ListTag();
        for (Tab t : tabs) {
            CompoundTag tt = new CompoundTag();
            tt.putString("Addr", t.address);
            tt.putString("State", t.state.name());
            tt.putString("Query", t.searchQuery);
            tabsTag.add(tt);
        }
        tag.put("Tabs", tabsTag);
        tag.putInt("Active", activeTab);
    }

    @Override
    public void loadState(CompoundTag tag) {
        if (!tag.contains("Tabs")) return;
        tabs.clear();
        ListTag tabsTag = tag.getList("Tabs", Tag.TAG_COMPOUND);
        for (int i = 0; i < tabsTag.size(); i++) {
            CompoundTag tt = tabsTag.getCompound(i);
            Tab t = new Tab();
            t.address = tt.getString("Addr");
            try { t.state = PageState.valueOf(tt.getString("State")); }
            catch (IllegalArgumentException e) { t.state = PageState.HOME; }
            t.searchQuery = tt.getString("Query");
            tabs.add(t);
        }
        if (tabs.isEmpty()) tabs.add(new Tab());
        activeTab = Math.min(tag.getInt("Active"), tabs.size() - 1);

        // Перезапрашиваем содержимое активной вкладки (контент не сохраняли —
        // он подтянется с сервера заново)
        Tab t = tab();
        if (t.state == PageState.LOADED || t.state == PageState.LOADING) {
            navigate(t.address);
        } else if (t.state == PageState.SEARCH && !t.searchQuery.isEmpty()) {
            doSearch(t.searchQuery);
        }
    }

    // ============================================================
    // ЗАКЛАДКИ — хранение в System/bookmarks
    // ============================================================

    private static final String BOOKMARKS_PATH = FileSystem.FOLDER_SYSTEM + "/bookmarks";

    private void loadBookmarks() {
        bookmarks.clear();
        MFile f = fileSystem.getFile(BOOKMARKS_PATH + MFile.Extension.TXT.ext);
        if (f == null) return;
        for (String line : f.getContent().split("\n")) {
            if (line.isBlank()) continue;
            int sep = line.indexOf('|');
            if (sep > 0) {
                bookmarks.add(new Bookmark(
                        line.substring(0, sep), line.substring(sep + 1)));
            } else {
                bookmarks.add(new Bookmark(line.trim(), line.trim()));
            }
        }
    }

    private void saveBookmarks() {
        StringBuilder sb = new StringBuilder();
        for (Bookmark b : bookmarks) {
            sb.append(b.address()).append('|').append(b.title()).append('\n');
        }
        MFolder sys = fileSystem.getFolder(FileSystem.FOLDER_SYSTEM);
        if (sys == null) return;
        MFile f = fileSystem.getFile(BOOKMARKS_PATH + MFile.Extension.TXT.ext);
        if (f == null) {
            f = fileSystem.createFile(
                    FileSystem.FOLDER_SYSTEM, "bookmarks", MFile.Extension.TXT);
        }
        if (f != null) {
            f.setContent(sb.toString());
            if (onSave != null) onSave.run();
        }
    }

    private boolean isBookmarked(String addr) {
        for (Bookmark b : bookmarks) if (b.address().equals(addr)) return true;
        return false;
    }

    private void toggleBookmark() {
        Tab t = tab();
        if (t.state == PageState.HOME) return;
        String addr = t.address;
        if (isBookmarked(addr)) {
            bookmarks.removeIf(b -> b.address().equals(addr));
        } else {
            String title = t.title.isEmpty() ? addr : t.title;
            bookmarks.add(new Bookmark(addr, title));
        }
        saveBookmarks();
    }

    // ============================================================
    // НАВИГАЦИЯ
    // ============================================================

    private void navigate(String raw) {
        String input = raw.trim();
        if (input.isEmpty()) return;

        Tab t = tab();

        // Домашняя страница
        if (input.equalsIgnoreCase(HOME_ADDRESS)) {
            openHome(t);
            return;
        }

        // Если это не похоже на адрес (нет точки) — трактуем как поиск
        if (!input.contains(".")) {
            doSearch(input);
            return;
        }

        String addr = MTCConstants.sanitizeAddress(input);
        if (addr.isEmpty()) { doSearch(input); return; }

        if (!t.address.isEmpty() && !t.address.equals(addr)
                && t.state != PageState.HOME) {
            t.history.add(t.address);
        }
        t.address   = addr;
        t.state     = PageState.LOADING;
        t.scroll    = 0;
        addressInput.setLength(0);
        addressInput.append(addr);

        MTCNetwork.CHANNEL.sendToServer(new RequestSitePacket(computerPos, addr));
    }

    private void openHome(Tab t) {
        t.state   = PageState.HOME;
        t.address = HOME_ADDRESS;
        t.title   = "Новая вкладка";
        t.scroll  = 0;
        addressInput.setLength(0);
    }

    private void doSearch(String query) {
        Tab t = tab();
        t.state       = PageState.SEARCH;
        t.searchQuery = query;
        t.title       = "Поиск: " + query;
        t.scroll      = 0;
        t.results     = new ArrayList<>();
        addressInput.setLength(0);
        addressInput.append(query);
        MTCNetwork.CHANNEL.sendToServer(new SearchSitesPacket(computerPos, query));
    }

    private void goBack() {
        Tab t = tab();
        if (t.history.isEmpty()) return;
        String prev = t.history.remove(t.history.size() - 1);
        t.address = prev;
        t.state   = PageState.LOADING;
        t.scroll  = 0;
        addressInput.setLength(0);
        addressInput.append(prev);
        MTCNetwork.CHANNEL.sendToServer(new RequestSitePacket(computerPos, prev));
    }

    // ============================================================
    // ВКЛАДКИ — управление
    // ============================================================

    private void newTab() {
        if (tabs.size() >= 8) return; // разумный лимит
        tabs.add(new Tab());
        activeTab = tabs.size() - 1;
        addressInput.setLength(0);
    }

    private void closeTab(int index) {
        if (tabs.size() <= 1) return; // всегда хотя бы одна вкладка
        tabs.remove(index);
        if (activeTab >= tabs.size()) activeTab = tabs.size() - 1;
        syncAddressInput();
    }

    private void syncAddressInput() {
        addressInput.setLength(0);
        Tab t = tab();
        if (t.state != PageState.HOME) addressInput.append(t.address);
    }

    // ============================================================
    // ПРИЁМ ОТВЕТОВ СЕРВЕРА
    // ============================================================

    @Override
    public void onSiteReceived(boolean found, String address,
                               String title, String content) {
        // Находим вкладку, ждущую этот адрес
        for (Tab t : tabs) {
            if (t.state == PageState.LOADING && t.address.equalsIgnoreCase(address)) {
                if (found) {
                    t.state   = PageState.LOADED;
                    t.title   = title;
                    t.content = content;
                    List<SiteRenderer.Segment> segs = renderer.parse(content);
                    t.lines = renderer.layout(segs, lastFont(), getPageWidth());
                } else {
                    t.state = PageState.NOT_FOUND;
                    t.title = "Не найдено";
                    t.lines = new ArrayList<>();
                }
                t.scroll = 0;
            }
        }
    }

    @Override
    public void onSearchResults(String query, List<InternetSystem.SearchHit> hits) {
        for (Tab t : tabs) {
            if (t.state == PageState.SEARCH && t.searchQuery.equalsIgnoreCase(query)) {
                t.results = hits;
            }
        }
    }

    // ============================================================
    // РЕНДЕР
    // ============================================================

    private Font cachedFont = null;
    private Font lastFont() {
        return cachedFont != null ? cachedFont : Minecraft.getInstance().font;
    }

    @Override
    protected void renderContent(GuiGraphics g, Font font, int mx, int my) {
        cachedFont = font;
        renderTabBar(g, font, mx, my);
        renderNavBar(g, font, mx, my);
        renderBookmarkBar(g, font, mx, my);

        Tab t = tab();
        switch (t.state) {
            case HOME    -> renderHome(g, font, mx, my);
            case SEARCH  -> renderSearch(g, font, mx, my);
            default      -> renderPage(g, font, mx, my);
        }
        renderStatusBar(g, font);
    }

    // --- Панель вкладок ---
    private void renderTabBar(GuiGraphics g, Font font, int mx, int my) {
        int bx = getContentX(), by = getContentY(), bw = getContentWidth();
        g.fill(bx, by, bx + bw, by + TAB_BAR_H, COLOR_CHROME_BG);

        int tx = bx;
        for (int i = 0; i < tabs.size(); i++) {
            int col = (i == activeTab) ? COLOR_TAB_ACTIVE : COLOR_TAB_INACTIVE;
            g.fill(tx, by + 2, tx + TAB_W, by + TAB_BAR_H, col);

            String tt = tabs.get(i).title;
            while (font.width(tt) > TAB_W - 18 && tt.length() > 1)
                tt = tt.substring(0, tt.length() - 1);
            g.drawString(font, tt, tx + 4, by + 5, 0xFF202124, false);

            // крестик закрытия
            g.drawString(font, "x", tx + TAB_W - 10, by + 5, 0xFF5F6368, false);
            tx += TAB_W + 1;
        }

        // кнопка "+"
        g.fill(tx, by + 2, tx + 16, by + TAB_BAR_H, COLOR_TAB_INACTIVE);
        g.drawString(font, "+", tx + 5, by + 5, 0xFF202124, false);
    }

    // --- Навигационная панель: назад, адрес, перейти, звезда ---
    private void renderNavBar(GuiGraphics g, Font font, int mx, int my) {
        int bx = getContentX(), by = getContentY() + TAB_BAR_H, bw = getContentWidth();
        g.fill(bx, by, bx + bw, by + NAV_BAR_H, 0xFFFFFFFF);
        g.fill(bx, by + NAV_BAR_H - 1, bx + bw, by + NAV_BAR_H, MTCColors.BORDER_DARK);

        int btnY = by + (NAV_BAR_H - ADDR_H) / 2;
        int backX = bx + 2;
        drawNavButton(g, font, backX, btnY, "←", !tab().history.isEmpty(), mx, my);

        int homeX = backX + NAV_BTN_W + 1;
        drawNavButton(g, font, homeX, btnY, "⌂", true, mx, my);

        // Адресная строка
        int addrX = homeX + NAV_BTN_W + 3;
        int starW = NAV_BTN_W;
        int addrW = bw - (addrX - bx) - starW - 6;
        g.fill(addrX, btnY, addrX + addrW, btnY + ADDR_H, COLOR_ADDR_BG);
        if (addressFocused) {
            g.fill(addrX, btnY, addrX + addrW, btnY + 1, COLOR_LINK_HOVER);
            g.fill(addrX, btnY + ADDR_H - 1, addrX + addrW, btnY + ADDR_H, COLOR_LINK_HOVER);
        }

        // Не показываем внутренний спец-адрес "home" в адресной строке
        String tabAddr = (tab().state == PageState.HOME
                || HOME_ADDRESS.equals(tab().address)) ? "" : tab().address;
        String shown = addressInput.length() > 0
                ? addressInput.toString()
                : tabAddr;
        String hint = "Введите адрес или запрос";
        if (shown.isEmpty() && !addressFocused) {
            g.drawString(font, hint, addrX + 4, btnY + 4, COLOR_HINT, false);
        } else {
            String disp = shown;
            while (font.width(disp) > addrW - 8 && disp.length() > 1)
                disp = disp.substring(1);
            g.drawString(font, disp, addrX + 4, btnY + 4, 0xFF202124, false);
            if (addressFocused && (cursorTimer % 30) < 18) {
                int cx = addrX + 4 + font.width(disp);
                g.fill(cx, btnY + 3, cx + 1, btnY + ADDR_H - 3, 0xFF202124);
            }
        }

        // Звезда закладки
        int starX = addrX + addrW + 3;
        boolean marked = tab().state != PageState.HOME && isBookmarked(tab().address);
        drawNavButton(g, font, starX, btnY, marked ? "★" : "☆", true, mx, my);
    }

    private void drawNavButton(GuiGraphics g, Font font, int bx, int by,
                               String label, boolean enabled, int mx, int my) {
        boolean hov = enabled && mx >= bx && mx <= bx + NAV_BTN_W
                && my >= by && my <= by + ADDR_H;
        if (hov) g.fill(bx, by, bx + NAV_BTN_W, by + ADDR_H, 0xFFE8EAED);
        int col = enabled ? 0xFF5F6368 : 0xFFBDC1C6;
        g.drawString(font, label, bx + (NAV_BTN_W - font.width(label)) / 2,
                by + 4, col, false);
    }

    // --- Панель закладок ---
    private void renderBookmarkBar(GuiGraphics g, Font font, int mx, int my) {
        int bx = getContentX(), by = getContentY() + TAB_BAR_H + NAV_BAR_H;
        int bw = getContentWidth();
        g.fill(bx, by, bx + bw, by + BOOKMARK_H, 0xFFF8F9FA);
        g.fill(bx, by + BOOKMARK_H - 1, bx + bw, by + BOOKMARK_H, MTCColors.BORDER_DARK);

        int x = bx + 4;
        for (Bookmark b : bookmarks) {
            String label = b.title().isEmpty() ? b.address() : b.title();
            if (font.width(label) > 70) {
                while (font.width(label + "…") > 70 && label.length() > 1)
                    label = label.substring(0, label.length() - 1);
                label = label + "…";
            }
            int w = font.width(label) + 8;
            if (x + w > bx + bw - 4) break;
            boolean hov = mx >= x && mx <= x + w && my >= by && my <= by + BOOKMARK_H;
            if (hov) g.fill(x, by + 1, x + w, by + BOOKMARK_H - 1, 0xFFE8EAED);
            g.drawString(font, label, x + 4, by + 4, 0xFF3C4043, false);
            x += w + 2;
        }
    }

    // --- Домашняя страница (Chrome-стиль) ---
    private void renderHome(GuiGraphics g, Font font, int mx, int my) {
        int px = getContentX(), py = pageTop(), pw = getContentWidth(), ph = pageHeight();
        g.fill(px, py, px + pw, py + ph, COLOR_PAGE_BG);

        // Логотип-заглушка по центру
        String logo = BRAND_NAME;
        g.drawString(font, logo, px + (pw - font.width(logo)) / 2, py + 30,
                0xFF1A73E8, false);

        // Большая поисковая строка по центру
        int boxW = Math.min(pw - 40, 260);
        int boxX = px + (pw - boxW) / 2;
        int boxY = py + 50;
        int boxH = 20;
        g.fill(boxX, boxY, boxX + boxW, boxY + boxH, COLOR_ADDR_BG);
        g.fill(boxX, boxY, boxX + boxW, boxY + 1, MTCColors.BORDER_DARK);
        g.fill(boxX, boxY, boxX + 1, boxY + boxH, MTCColors.BORDER_DARK);
        if (homeSearchFocused) {
            g.fill(boxX, boxY + boxH - 1, boxX + boxW, boxY + boxH, COLOR_LINK_HOVER);
        }

        String q = homeSearchInput.toString();
        if (q.isEmpty() && !homeSearchFocused) {
            g.drawString(font, "Поиск в сети", boxX + 8, boxY + 6, COLOR_HINT, false);
        } else {
            String disp = q;
            while (font.width(disp) > boxW - 16 && disp.length() > 1)
                disp = disp.substring(1);
            g.drawString(font, disp, boxX + 8, boxY + 6, 0xFF202124, false);
            if (homeSearchFocused && (cursorTimer % 30) < 18) {
                int cx = boxX + 8 + font.width(disp);
                g.fill(cx, boxY + 5, cx + 1, boxY + boxH - 5, 0xFF202124);
            }
        }

        // Плитки закладок под поиском
        int tileY = boxY + boxH + 16;
        int tileSize = 34, gap = 10;
        int perRow = Math.max(1, (pw - 20) / (tileSize + gap));
        int totalW = Math.min(bookmarks.size(), perRow) * (tileSize + gap) - gap;
        int startX = px + (pw - Math.max(totalW, 0)) / 2;

        for (int i = 0; i < bookmarks.size() && i < perRow * 2; i++) {
            int col = i % perRow, row = i / perRow;
            int tx = startX + col * (tileSize + gap);
            int ty = tileY + row * (tileSize + 16);
            Bookmark b = bookmarks.get(i);
            boolean hov = mx >= tx && mx <= tx + tileSize
                    && my >= ty && my <= ty + tileSize;
            g.fill(tx, ty, tx + tileSize, ty + tileSize, hov ? 0xFFE8EAED : 0xFFF1F3F4);
            // первая буква как «иконка»
            String letter = b.title().isEmpty() ? "?" : b.title().substring(0, 1).toUpperCase();
            g.drawString(font, letter, tx + tileSize / 2 - 2, ty + tileSize / 2 - 4,
                    0xFF1A73E8, false);
            String lbl = b.title();
            while (font.width(lbl) > tileSize + gap && lbl.length() > 1)
                lbl = lbl.substring(0, lbl.length() - 1);
            g.drawString(font, lbl, tx + (tileSize - font.width(lbl)) / 2,
                    ty + tileSize + 2, 0xFF5F6368, false);
        }

        if (bookmarks.isEmpty()) {
            String hint = "Добавьте сайты в закладки звёздочкой ★";
            g.drawString(font, hint, px + (pw - font.width(hint)) / 2, tileY,
                    COLOR_HINT, false);
        }
    }

    // --- Страница результатов поиска ---
    private void renderSearch(GuiGraphics g, Font font, int mx, int my) {
        int px = getContentX(), py = pageTop(), pw = getContentWidth(), ph = pageHeight();
        g.fill(px, py, px + pw, py + ph, COLOR_PAGE_BG);

        Tab t = tab();
        int y = py + PAGE_PADDING - t.scroll * LINE_HEIGHT;

        g.drawString(font, "Результаты по запросу: " + t.searchQuery,
                px + PAGE_PADDING, py + 2, COLOR_HINT, false);
        y += 14;

        if (t.results.isEmpty()) {
            g.drawString(font, "Ничего не найдено", px + PAGE_PADDING, y, COLOR_HINT, false);
            return;
        }

        for (InternetSystem.SearchHit hit : t.results) {
            if (y > py + ph) break;
            if (y >= py) {
                // заголовок-ссылка
                boolean hov = mx >= px + PAGE_PADDING && mx <= px + pw - PAGE_PADDING
                        && my >= y && my <= y + LINE_HEIGHT;
                String title = hit.title().isEmpty() ? hit.address() : hit.title();
                g.drawString(font, title, px + PAGE_PADDING, y,
                        hov ? COLOR_LINK_HOVER : COLOR_LINK, false);
                // адрес зелёным
                g.drawString(font, hit.address(), px + PAGE_PADDING, y + 10,
                        0xFF0F7B36, false);
                // сниппет
                String snip = hit.snippet();
                while (font.width(snip) > pw - PAGE_PADDING * 2 && snip.length() > 1)
                    snip = snip.substring(0, snip.length() - 1);
                g.drawString(font, snip, px + PAGE_PADDING, y + 20, COLOR_SNIPPET, false);
            }
            y += 36;
        }
    }

    // --- Обычная страница сайта ---
    private void renderPage(GuiGraphics g, Font font, int mx, int my) {
        int px = getContentX(), py = pageTop(), pw = getContentWidth(), ph = pageHeight();
        g.fill(px, py, px + pw, py + ph, COLOR_PAGE_BG);

        Tab t = tab();
        if (t.state == PageState.LOADING) {
            g.drawString(font, "Загрузка...", px + PAGE_PADDING, py + PAGE_PADDING,
                    COLOR_HINT, false);
            return;
        }
        if (t.state == PageState.NOT_FOUND) {
            g.drawString(font, "Сайт не найден: " + t.address,
                    px + PAGE_PADDING, py + PAGE_PADDING, 0xFFAA0000, false);
            return;
        }

        int visible = getVisibleLines();
        cachedTotalRows = t.lines.size();
        cachedMaxScroll = Math.max(0, cachedTotalRows - visible);
        if (t.scroll > cachedMaxScroll) t.scroll = cachedMaxScroll;
        if (t.scroll < 0) t.scroll = 0;

        int drawY = py + PAGE_PADDING;
        int rowsDrawn = 0, rowIndex = 0;
        for (SiteRenderer.RenderedLine line : t.lines) {
            int lineH = line.isHeading ? HEADING_HEIGHT : LINE_HEIGHT;
            if (rowIndex < t.scroll) { rowIndex++; continue; }
            if (rowsDrawn >= visible) break;

            int drawX = px + PAGE_PADDING;
            for (SiteRenderer.Segment seg : line.segments) {
                int color = seg.color;
                boolean linkHover = seg.isLink()
                        && mx >= drawX && mx <= drawX + font.width(seg.text)
                        && my >= drawY && my <= drawY + lineH;
                if (linkHover) color = COLOR_LINK_HOVER;
                g.drawString(font, seg.text, drawX, drawY, color, false);
                if (seg.isLink()) {
                    int uw = font.width(seg.text);
                    g.fill(drawX, drawY + 9, drawX + uw, drawY + 10, color);
                }
                drawX += font.width(seg.text);
            }
            drawY += lineH;
            rowsDrawn++;
            rowIndex++;
        }
    }

    private void renderStatusBar(GuiGraphics g, Font font) {
        int sx = getContentX(), sw = getContentWidth();
        int sy = getContentY() + getContentHeight() - STATUS_BAR_H;
        g.fill(sx, sy, sx + sw, sy + STATUS_BAR_H, COLOR_CHROME_BG);
        Tab t = tab();
        String status = switch (t.state) {
            case HOME      -> "Домашняя страница";
            case LOADING   -> "Загрузка " + t.address + "...";
            case LOADED    -> t.title;
            case NOT_FOUND -> "Не найдено";
            case SEARCH    -> "Поиск: " + t.searchQuery;
        };
        g.drawString(font, status, sx + 4, sy + 2, MTCColors.TEXT, false);
    }

    // ============================================================
    // КЛИКИ
    // ============================================================

    @Override
    protected boolean onContentClicked(int mx, int my, int button) {
        int bx = getContentX(), by = getContentY(), bw = getContentWidth();

        // --- Панель вкладок ---
        if (my >= by && my <= by + TAB_BAR_H) {
            int tx = bx;
            for (int i = 0; i < tabs.size(); i++) {
                // крестик
                if (mx >= tx + TAB_W - 12 && mx <= tx + TAB_W
                        && my >= by + 2) {
                    closeTab(i);
                    return true;
                }
                if (mx >= tx && mx <= tx + TAB_W) {
                    activeTab = i;
                    syncAddressInput();
                    return true;
                }
                tx += TAB_W + 1;
            }
            // "+"
            if (mx >= tx && mx <= tx + 16) { newTab(); return true; }
            return true;
        }

        // --- Навигационная панель ---
        int navY = by + TAB_BAR_H;
        if (my >= navY && my <= navY + NAV_BAR_H) {
            int btnY = navY + (NAV_BAR_H - ADDR_H) / 2;
            int backX = bx + 2;
            if (inRect(mx, my, backX, btnY, NAV_BTN_W, ADDR_H)) { goBack(); return true; }
            int homeX = backX + NAV_BTN_W + 1;
            if (inRect(mx, my, homeX, btnY, NAV_BTN_W, ADDR_H)) { openHome(tab()); return true; }

            int addrX = homeX + NAV_BTN_W + 3;
            int addrW = bw - (addrX - bx) - NAV_BTN_W - 6;
            if (inRect(mx, my, addrX, btnY, addrW, ADDR_H)) {
                addressFocused = true; homeSearchFocused = false; return true;
            }
            int starX = addrX + addrW + 3;
            if (inRect(mx, my, starX, btnY, NAV_BTN_W, ADDR_H)) {
                toggleBookmark(); return true;
            }
            addressFocused = false;
            return true;
        }

        // --- Панель закладок ---
        int bmY = by + TAB_BAR_H + NAV_BAR_H;
        if (my >= bmY && my <= bmY + BOOKMARK_H) {
            int x = bx + 4;
            Font font = lastFont();
            for (Bookmark b : bookmarks) {
                String label = b.title().isEmpty() ? b.address() : b.title();
                if (font.width(label) > 70) {
                    while (font.width(label + "…") > 70 && label.length() > 1)
                        label = label.substring(0, label.length() - 1);
                    label = label + "…";
                }
                int w = font.width(label) + 8;
                if (mx >= x && mx <= x + w) { navigate(b.address()); return true; }
                x += w + 2;
            }
            return true;
        }

        // --- Контент ---
        addressFocused = false;
        Tab t = tab();
        if (t.state == PageState.HOME) {
            return clickHome(mx, my);
        } else if (t.state == PageState.SEARCH) {
            return clickSearch(mx, my);
        } else if (t.state == PageState.LOADED) {
            String link = findLinkAt(mx, my);
            if (link != null) { navigate(link); return true; }
        }
        return true;
    }

    private boolean clickHome(int mx, int my) {
        int px = getContentX(), py = pageTop(), pw = getContentWidth();
        int boxW = Math.min(pw - 40, 260);
        int boxX = px + (pw - boxW) / 2;
        int boxY = py + 50;
        if (inRect(mx, my, boxX, boxY, boxW, 20)) {
            homeSearchFocused = true; addressFocused = false; return true;
        }
        homeSearchFocused = false;

        // плитки закладок
        int tileY = boxY + 20 + 16, tileSize = 34, gap = 10;
        int perRow = Math.max(1, (pw - 20) / (tileSize + gap));
        int totalW = Math.min(bookmarks.size(), perRow) * (tileSize + gap) - gap;
        int startX = px + (pw - Math.max(totalW, 0)) / 2;
        for (int i = 0; i < bookmarks.size() && i < perRow * 2; i++) {
            int col = i % perRow, row = i / perRow;
            int tx = startX + col * (tileSize + gap);
            int ty = tileY + row * (tileSize + 16);
            if (inRect(mx, my, tx, ty, tileSize, tileSize)) {
                navigate(bookmarks.get(i).address());
                return true;
            }
        }
        return true;
    }

    private boolean clickSearch(int mx, int my) {
        int px = getContentX(), py = pageTop(), pw = getContentWidth();
        Tab t = tab();
        int y = py + PAGE_PADDING - t.scroll * LINE_HEIGHT + 14;
        for (InternetSystem.SearchHit hit : t.results) {
            if (mx >= px + PAGE_PADDING && mx <= px + pw - PAGE_PADDING
                    && my >= y && my <= y + 30) {
                navigate(hit.address());
                return true;
            }
            y += 36;
        }
        return true;
    }

    private String findLinkAt(int mx, int my) {
        int px = getContentX(), py = pageTop();
        Font font = lastFont();
        Tab t = tab();
        int drawY = py + PAGE_PADDING;
        int visible = getVisibleLines();
        int rowsDrawn = 0, rowIndex = 0;
        for (SiteRenderer.RenderedLine line : t.lines) {
            int lineH = line.isHeading ? HEADING_HEIGHT : LINE_HEIGHT;
            if (rowIndex < t.scroll) { rowIndex++; continue; }
            if (rowsDrawn >= visible) break;
            int drawX = px + PAGE_PADDING;
            for (SiteRenderer.Segment seg : line.segments) {
                int segW = font.width(seg.text);
                if (seg.isLink() && mx >= drawX && mx <= drawX + segW
                        && my >= drawY && my <= drawY + lineH) {
                    return seg.linkAddr;
                }
                drawX += segW;
            }
            drawY += lineH;
            rowsDrawn++;
            rowIndex++;
        }
        return null;
    }

    // ============================================================
    // КЛАВИАТУРА
    // ============================================================

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (addressFocused) {
            switch (keyCode) {
                case 257, 335 -> { navigate(addressInput.toString()); addressFocused = false; return true; }
                case 259 -> { if (addressInput.length() > 0) addressInput.deleteCharAt(addressInput.length() - 1); return true; }
                case 256 -> { addressFocused = false; return true; }
            }
            return true;
        }
        if (homeSearchFocused) {
            switch (keyCode) {
                case 257, 335 -> { doSearch(homeSearchInput.toString()); homeSearchInput.setLength(0); homeSearchFocused = false; return true; }
                case 259 -> { if (homeSearchInput.length() > 0) homeSearchInput.deleteCharAt(homeSearchInput.length() - 1); return true; }
                case 256 -> { homeSearchFocused = false; return true; }
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        if (c < 0x20) return false;
        if (addressFocused) {
            if (addressInput.length() < MTCConstants.MAX_SITE_TITLE_LENGTH)
                addressInput.append(c);
            return true;
        }
        if (homeSearchFocused) {
            if (homeSearchInput.length() < MTCConstants.MAX_SITE_TITLE_LENGTH)
                homeSearchInput.append(c);
            return true;
        }
        return false;
    }

    // ============================================================
    // СКРОЛЛ / ТИК / ЗАКРЫТИЕ
    // ============================================================

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (!isOverWindow((int) mx, (int) my)) return false;
        Tab t = tab();
        t.scroll -= (int) Math.signum(delta) * SCROLL_SPEED;
        if (t.scroll < 0) t.scroll = 0;
        return true;
    }

    @Override
    public void tick() { cursorTimer++; }

    @Override
    public void close() {
        BrowserInbox.clearListener(this);
        super.close();
    }

    // ============================================================
    // ВСПОМОГАТЕЛЬНЫЕ
    // ============================================================

    private boolean inRect(int mx, int my, int rx, int ry, int rw, int rh) {
        return mx >= rx && mx <= rx + rw && my >= ry && my <= ry + rh;
    }

    private int pageTop() {
        return getContentY() + TAB_BAR_H + NAV_BAR_H + BOOKMARK_H;
    }

    private int pageHeight() {
        return getContentHeight() - TAB_BAR_H - NAV_BAR_H - BOOKMARK_H - STATUS_BAR_H;
    }

    private int getPageWidth() {
        return getContentWidth() - SCROLLBAR_W - PAGE_PADDING * 2;
    }

    private int getVisibleLines() {
        return Math.max(1, (pageHeight() - PAGE_PADDING * 2) / LINE_HEIGHT);
    }
}
