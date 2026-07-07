// src/main/java/com/m1ght/mtc/client/internet/SiteRenderer.java

package com.m1ght.mtc.client.internet;

import com.m1ght.mtc.client.gui.MTCColors;
import net.minecraft.client.gui.Font;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.List;

/**
 * Простой HTML-подобный парсер и модель отрисовки страницы сайта.
 *
 * Поддерживаемые теги (подмножество HTML):
 *   <h1>...</h1>      — крупный заголовок
 *   <p>...</p>        — абзац (с отступом снизу)
 *   <b>...</b>        — жирный (эмуляция — другим цветом-акцентом)
 *   <a href="addr">текст</a> — ссылка на другой сайт
 *   <color=#RRGGBB>...</color> — цвет текста
 *   <br>              — перенос строки
 *
 * Парсер устойчив к «грязному» вводу: неизвестные теги игнорируются,
 * незакрытые теги не роняют рендер.
 */
@OnlyIn(Dist.CLIENT)
public class SiteRenderer {

    // ============================================================
    // ЭЛЕМЕНТ СТРАНИЦЫ — кусочек текста со стилем
    // ============================================================

    public static class Segment {
        public final String  text;
        public final int     color;
        public final boolean heading;   // крупный заголовок
        public final boolean bold;
        public final String  linkAddr;  // null если не ссылка

        public Segment(String text, int color, boolean heading,
                       boolean bold, String linkAddr) {
            this.text     = text;
            this.color    = color;
            this.heading  = heading;
            this.bold     = bold;
            this.linkAddr = linkAddr;
        }

        public boolean isLink() { return linkAddr != null; }
    }

    // Готовая к отрисовке строка (после переноса по ширине)
    public static class RenderedLine {
        public final List<Segment> segments = new ArrayList<>();
        public boolean isHeading = false;
    }

    // ============================================================
    // СОСТОЯНИЕ ПАРСЕРА
    // ============================================================

    private final List<Segment> segments = new ArrayList<>();

    // Текущий стиль (стек цветов для вложенных <color>)
    private int     curColor   = MTCColors.TEXT;
    private boolean curHeading = false;
    private boolean curBold    = false;
    private String  curLink    = null;

    // ============================================================
    // ПУБЛИЧНЫЙ ВХОД
    // ============================================================

    /**
     * Разбирает контент сайта в плоский список сегментов.
     * Перенос по ширине делается отдельно в layout().
     */
    public List<Segment> parse(String content) {
        segments.clear();
        curColor   = MTCColors.TEXT;
        curHeading = false;
        curBold    = false;
        curLink    = null;

        if (content == null) return segments;

        int i = 0;
        int n = content.length();
        StringBuilder textBuf = new StringBuilder();

        while (i < n) {
            char c = content.charAt(i);
            if (c == '<') {
                int close = content.indexOf('>', i);
                if (close < 0) {
                    // незакрытая скобка — трактуем как текст
                    textBuf.append(c);
                    i++;
                    continue;
                }
                // Сначала сбрасываем накопленный текст
                flushText(textBuf);

                String tag = content.substring(i + 1, close).trim();
                applyTag(tag);
                i = close + 1;
            } else {
                textBuf.append(c);
                i++;
            }
        }
        flushText(textBuf);
        return new ArrayList<>(segments);
    }

    // Сохраняем накопленный текст как сегмент с текущим стилем
    private void flushText(StringBuilder buf) {
        if (buf.length() == 0) return;
        segments.add(new Segment(
                buf.toString(), curColor, curHeading, curBold, curLink));
        buf.setLength(0);
    }

    // Применяем тег к текущему стилю
    private void applyTag(String tag) {
        String lower = tag.toLowerCase();

        if (lower.equals("br") || lower.equals("br/")) {
            // Явный перенос строки — пустой сегмент-маркер
            segments.add(new Segment("\n", curColor, false, false, null));
        } else if (lower.equals("h1")) {
            curHeading = true;
        } else if (lower.equals("/h1")) {
            curHeading = false;
            segments.add(new Segment("\n", curColor, false, false, null));
        } else if (lower.equals("p")) {
            // начало абзаца — ничего, конец даст перенос
        } else if (lower.equals("/p")) {
            segments.add(new Segment("\n\n", curColor, false, false, null));
        } else if (lower.equals("b")) {
            curBold = true;
        } else if (lower.equals("/b")) {
            curBold = false;
        } else if (lower.startsWith("a ") || lower.startsWith("a\t")) {
            curLink = extractAttr(tag, "href");
            if (curLink != null) curLink = curLink.toLowerCase();
            curColor = 0xFF1084D0; // цвет ссылки
        } else if (lower.equals("/a")) {
            curLink  = null;
            curColor = MTCColors.TEXT;
        } else if (lower.startsWith("color=")) {
            curColor = parseColor(tag.substring(6), curColor);
        } else if (lower.equals("/color")) {
            curColor = MTCColors.TEXT;
        }
        // неизвестные теги игнорируем
    }

    // Достаём значение атрибута вида href="..." или href='...'
    private String extractAttr(String tag, String attr) {
        int idx = tag.toLowerCase().indexOf(attr.toLowerCase() + "=");
        if (idx < 0) return null;
        int start = idx + attr.length() + 1;
        if (start >= tag.length()) return null;

        char quote = tag.charAt(start);
        if (quote == '"' || quote == '\'') {
            int end = tag.indexOf(quote, start + 1);
            if (end < 0) return null;
            return tag.substring(start + 1, end);
        }
        // без кавычек — до пробела
        int end = tag.indexOf(' ', start);
        if (end < 0) end = tag.length();
        return tag.substring(start, end);
    }

    // Парсим #RRGGBB в ARGB int
    private int parseColor(String hex, int fallback) {
        hex = hex.trim().replace("\"", "").replace("'", "");
        if (hex.startsWith("#")) hex = hex.substring(1);
        try {
            int rgb = Integer.parseInt(hex, 16);
            return 0xFF000000 | (rgb & 0xFFFFFF);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    // ============================================================
    // LAYOUT — перенос сегментов по ширине области
    // ============================================================

    /**
     * Раскладывает сегменты в строки с учётом ширины. Переносит по словам.
     * Маркеры "\n" / "\n\n" дают пустые строки.
     */
    public List<RenderedLine> layout(List<Segment> segs, Font font, int maxWidth) {
        List<RenderedLine> lines = new ArrayList<>();
        RenderedLine current = new RenderedLine();
        int curWidth = 0;

        for (Segment seg : segs) {
            // Обработка маркеров перевода строки
            if (seg.text.equals("\n") || seg.text.equals("\n\n")) {
                lines.add(current);
                if (seg.text.equals("\n\n")) lines.add(new RenderedLine());
                current = new RenderedLine();
                curWidth = 0;
                continue;
            }

            if (seg.heading) current.isHeading = true;

            // Разбиваем сегмент на слова, переносим по ширине
            String[] words = seg.text.split(" ", -1);
            for (int w = 0; w < words.length; w++) {
                String word = words[w];
                String piece = (w < words.length - 1) ? word + " " : word;
                if (piece.isEmpty()) continue;

                int pieceW = font.width(piece);
                if (curWidth + pieceW > maxWidth && curWidth > 0) {
                    lines.add(current);
                    current = new RenderedLine();
                    curWidth = 0;
                }
                current.segments.add(new Segment(
                        piece, seg.color, seg.heading, seg.bold, seg.linkAddr));
                curWidth += pieceW;
            }
        }
        lines.add(current);
        return lines;
    }
}
