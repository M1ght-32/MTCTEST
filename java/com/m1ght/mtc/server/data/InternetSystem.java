// src/main/java/com/m1ght/mtc/server/data/InternetSystem.java

package com.m1ght.mtc.server.data;

import com.m1ght.mtc.common.internet.SiteData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Глобальный реестр внутреннего интернета.
 *
 * Хранится на уровне МИРА (SavedData в Overworld), а не на блоке-компьютере —
 * иначе сайт, опубликованный с одного ПК, не открылся бы с другого.
 *
 * Отвечает за:
 *  - реестр сайтов (адрес -> SiteData)
 *  - выдачу уникальных IP-адресов компьютерам
 */
public class InternetSystem extends SavedData {

    // Имя .dat файла в data/ папке мира
    private static final String DATA_NAME = "mtc_internet";

    // ============================================================
    // ДАННЫЕ
    // ============================================================

    // Реестр сайтов: адрес (нижний регистр) -> сайт
    private final Map<String, SiteData> sites = new HashMap<>();

    // Счётчик для выдачи уникальных IP компьютерам
    private int nextIpCounter = 1;

    // ============================================================
    // ДОСТУП (только сервер)
    // ============================================================

    /**
     * Получить (или создать) InternetSystem для мира.
     * Привязан к Overworld — он никогда не выгружается, идеален для глобальных данных.
     */
    public static InternetSystem get(MinecraftServer server) {
        DimensionDataStorage storage = server.overworld().getDataStorage();
        // 1.20.1 API: computeIfAbsent(loader, factory, name)
        InternetSystem sys = storage.computeIfAbsent(
                InternetSystem::load,
                InternetSystem::new,
                DATA_NAME
        );
        // Гарантируем наличие встроенных системных сайтов
        sys.ensureSystemSites();
        return sys;
    }

    // ============================================================
    // ВСТРОЕННЫЕ СИСТЕМНЫЕ САЙТЫ
    // ============================================================

    // Создаёт системные сайты при первом обращении (поисковик и т.п.)
    private void ensureSystemSites() {
        if (!sites.containsKey("search.mtc")) {
            String content =
                    "<h1>MTC Search</h1>"
                            + "<p>Добро пожаловать во внутреннюю сеть.</p>"
                            + "<p>Введите адрес сайта в адресной строке, либо "
                            + "перейдите на <a href=\"help.mtc\">справку</a>.</p>";
            sites.put("search.mtc", new SiteData(
                    "search.mtc", "MTC Search", content,
                    SiteData.OwnerType.SYSTEM, "system"));
            setDirty();
        }

        if (!sites.containsKey("help.mtc")) {
            String content =
                    "<h1>Справка</h1>"
                            + "<p>Чтобы создать свой сайт, напишите его в файле с "
                            + "расширением .site и опубликуйте.</p>"
                            + "<p>Вернуться на <a href=\"search.mtc\">главную</a>.</p>";
            sites.put("help.mtc", new SiteData(
                    "help.mtc", "Справка", content,
                    SiteData.OwnerType.SYSTEM, "system"));
            setDirty();
        }
    }

    // Удобный доступ из серверного Level
    public static InternetSystem get(Level level) {
        if (level.isClientSide() || level.getServer() == null) {
            throw new IllegalStateException(
                    "InternetSystem доступен только на сервере!");
        }
        return get(level.getServer());
    }

    // ============================================================
    // САЙТЫ
    // ============================================================

    @Nullable
    public SiteData getSite(String address) {
        if (address == null) return null;
        return sites.get(address.toLowerCase());
    }

    public boolean hasSite(String address) {
        return address != null && sites.containsKey(address.toLowerCase());
    }

    /**
     * Опубликовать/обновить сайт. Возвращает false, если адрес занят ДРУГИМ владельцем.
     */
    public boolean publishSite(SiteData site) {
        String addr = site.getAddress();
        SiteData existing = sites.get(addr);

        // Адрес занят другим владельцем — публикация запрещена
        if (existing != null && !existing.getOwnerId().equals(site.getOwnerId())) {
            return false;
        }

        sites.put(addr, site);
        setDirty();
        return true;
    }

    /**
     * Удалить сайт. Может только владелец (ownerId совпадает) либо forced (система).
     */
    public boolean removeSite(String address, String requesterId, boolean forced) {
        String addr = address.toLowerCase();
        SiteData existing = sites.get(addr);
        if (existing == null) return false;
        if (!forced && !existing.getOwnerId().equals(requesterId)) return false;

        sites.remove(addr);
        setDirty();
        return true;
    }

    public Map<String, SiteData> getAllSites() {
        return sites;
    }

    // ============================================================
    // ПОИСК ПО КЛЮЧЕВЫМ СЛОВАМ
    // ============================================================

    // Результат поиска: адрес + заголовок + краткий сниппет
    public record SearchHit(String address, String title, String snippet) {}

    /**
     * Ищет сайты по запросу: совпадение в адресе/заголовке/контенте.
     * Ранжирование простое: адрес > заголовок > контент.
     */
    public List<SearchHit> search(String query, int limit) {
        List<SearchHit> hits = new ArrayList<>();
        if (query == null) return hits;

        String q = query.toLowerCase().trim();
        if (q.isEmpty()) return hits;

        // Считаем «вес» каждого сайта и собираем подходящие
        List<int[]> scored = new ArrayList<>(); // [индекс в списке, вес]
        List<SiteData> list = new ArrayList<>(sites.values());

        for (int i = 0; i < list.size(); i++) {
            SiteData s = list.get(i);
            int score = 0;
            if (s.getAddress().toLowerCase().contains(q)) score += 100;
            if (s.getTitle().toLowerCase().contains(q))   score += 50;
            if (s.getContent().toLowerCase().contains(q)) score += 10;
            if (score > 0) scored.add(new int[]{i, score});
        }

        // Сортируем по убыванию веса
        scored.sort((a, b) -> Integer.compare(b[1], a[1]));

        for (int[] sc : scored) {
            if (hits.size() >= limit) break;
            SiteData s = list.get(sc[0]);
            hits.add(new SearchHit(
                    s.getAddress(), s.getTitle(), makeSnippet(s.getContent(), q)));
        }
        return hits;
    }

    // Делает короткий сниппет вокруг найденного слова (без HTML-тегов)
    private String makeSnippet(String content, String q) {
        String plain = content.replaceAll("<[^>]*>", " ").replaceAll("\\s+", " ").trim();
        String lower = plain.toLowerCase();
        int idx = lower.indexOf(q);
        if (idx < 0) {
            return plain.length() > 80 ? plain.substring(0, 80) + "..." : plain;
        }
        int start = Math.max(0, idx - 30);
        int end   = Math.min(plain.length(), idx + 50);
        String snip = plain.substring(start, end);
        if (start > 0) snip = "..." + snip;
        if (end < plain.length()) snip = snip + "...";
        return snip;
    }

    // ============================================================
    // IP-АДРЕСА
    // ============================================================

    /**
     * Выдать новый уникальный IP компьютеру. Формат — простой числовой,
     * например "10.0.0.42" (внутренний, не настоящий).
     */
    public String allocateIp() {
        int id = nextIpCounter++;
        setDirty();
        // Раскладываем число в псевдо-IP вид
        int a = (id >> 16) & 0xFF;
        int b = (id >> 8)  & 0xFF;
        int c = id & 0xFF;
        return "10." + a + "." + b + "." + c;
    }

    // ============================================================
    // NBT — сохранение и загрузка
    // ============================================================

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag sitesTag = new ListTag();
        for (SiteData site : sites.values()) {
            sitesTag.add(site.toNBT());
        }
        tag.put("Sites", sitesTag);
        tag.putInt("NextIpCounter", nextIpCounter);
        return tag;
    }

    // Конструктор для новой (пустой) системы
    public InternetSystem() {
    }

    // Загрузка из NBT
    public static InternetSystem load(CompoundTag tag) {
        InternetSystem sys = new InternetSystem();

        ListTag sitesTag = tag.getList("Sites", Tag.TAG_COMPOUND);
        for (int i = 0; i < sitesTag.size(); i++) {
            SiteData site = SiteData.fromNBT(sitesTag.getCompound(i));
            sys.sites.put(site.getAddress(), site);
        }

        sys.nextIpCounter = Math.max(1, tag.getInt("NextIpCounter"));
        return sys;
    }
}
