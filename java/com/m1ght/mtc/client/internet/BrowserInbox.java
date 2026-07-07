// src/main/java/com/m1ght/mtc/client/internet/BrowserInbox.java

package com.m1ght.mtc.client.internet;

import com.m1ght.mtc.server.data.InternetSystem;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;

/**
 * Клиентский «почтовый ящик» браузера для ответов сервера.
 *
 * Сетевые пакеты обрабатываются вне UI, поэтому ответ сайта складывается сюда,
 * а открытое окно браузера регистрирует слушателя и получает данные.
 *
 * Хранит только ОДИН активный слушатель — в каждый момент времени активен
 * один браузер (окно в фокусе перерегистрирует себя).
 */
@OnlyIn(Dist.CLIENT)
public final class BrowserInbox {

    private BrowserInbox() {}

    // Слушатель ответов сервера (реализуется окном браузера)
    public interface SiteListener {
        void onSiteReceived(boolean found, String address,
                            String title, String content);

        // Результаты поиска по ключевым словам
        void onSearchResults(String query, List<InternetSystem.SearchHit> hits);
    }

    private static SiteListener listener = null;

    // Окно браузера регистрирует себя при открытии
    public static void setListener(SiteListener l) {
        listener = l;
    }

    // Окно снимает регистрацию при закрытии (если это всё ещё оно)
    public static void clearListener(SiteListener l) {
        if (listener == l) listener = null;
    }

    // Вызывается из SiteResponsePacket на клиенте
    public static void deliverSite(boolean found, String address,
                                   String title, String content) {
        if (listener != null) {
            listener.onSiteReceived(found, address, title, content);
        }
    }

    // Вызывается из SearchResultsPacket на клиенте
    public static void deliverSearch(String query,
                                     List<InternetSystem.SearchHit> hits) {
        if (listener != null) {
            listener.onSearchResults(query, hits);
        }
    }
}
