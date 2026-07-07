// src/main/java/com/m1ght/mtc/common/internet/SiteData.java

package com.m1ght.mtc.common.internet;

import net.minecraft.nbt.CompoundTag;

/**
 * Один сайт во внутреннем интернете.
 *
 * Модель лежит в common, потому что она и сохраняется на сервере (в InternetSystem),
 * и отправляется клиенту для отображения в браузере.
 *
 * Сайт адресуется по строке-адресу (аналог домена), например "news.mtc".
 */
public class SiteData {

    // ============================================================
    // ТИП ВЛАДЕЛЬЦА
    // ============================================================

    public enum OwnerType {
        SYSTEM,   // встроенный системный сайт (поисковик и т.п.)
        PLAYER    // опубликован игроком из .site файла
    }

    // ============================================================
    // ПОЛЯ
    // ============================================================

    // Адрес сайта (уникальный ключ), хранится в нижнем регистре
    private final String address;

    // Заголовок сайта (для вкладки/поисковика)
    private String title;

    // Содержимое сайта (разметка; формат определим на этапе рендера браузера)
    private String content;

    // Кто владелец
    private final OwnerType ownerType;

    // Идентификатор владельца: для PLAYER — UUID игрока, для SYSTEM — "system"
    private final String ownerId;

    // Когда опубликован/обновлён (мс)
    private long updatedAt;

    // ============================================================
    // КОНСТРУКТОР
    // ============================================================

    public SiteData(String address, String title, String content,
                    OwnerType ownerType, String ownerId) {
        this.address   = address.toLowerCase();
        this.title     = title;
        this.content   = content;
        this.ownerType = ownerType;
        this.ownerId   = ownerId;
        this.updatedAt = System.currentTimeMillis();
    }

    // ============================================================
    // ГЕТТЕРЫ / СЕТТЕРЫ
    // ============================================================

    public String    getAddress()   { return address; }
    public String    getTitle()     { return title; }
    public String    getContent()   { return content; }
    public OwnerType getOwnerType() { return ownerType; }
    public String    getOwnerId()   { return ownerId; }
    public long      getUpdatedAt() { return updatedAt; }

    public boolean isSystem() { return ownerType == OwnerType.SYSTEM; }

    // Обновить содержимое сайта (например при повторной публикации)
    public void update(String title, String content) {
        this.title     = title;
        this.content   = content;
        this.updatedAt = System.currentTimeMillis();
    }

    // ============================================================
    // NBT
    // ============================================================

    public CompoundTag toNBT() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Address",   address);
        tag.putString("Title",     title);
        tag.putString("Content",   content);
        tag.putString("OwnerType", ownerType.name());
        tag.putString("OwnerId",   ownerId);
        tag.putLong("UpdatedAt",   updatedAt);
        return tag;
    }

    public static SiteData fromNBT(CompoundTag tag) {
        OwnerType type;
        try {
            type = OwnerType.valueOf(tag.getString("OwnerType"));
        } catch (IllegalArgumentException e) {
            type = OwnerType.PLAYER;
        }

        SiteData site = new SiteData(
                tag.getString("Address"),
                tag.getString("Title"),
                tag.getString("Content"),
                type,
                tag.getString("OwnerId")
        );
        site.updatedAt = tag.getLong("UpdatedAt");
        return site;
    }
}
