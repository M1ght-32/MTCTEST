// src/main/java/com/m1ght/mtc/common/network/MTCNetwork.java

package com.m1ght.mtc.common.network;

import com.m1ght.mtc.MTC;
import com.m1ght.mtc.common.network.packets.PublishSitePacket;
import com.m1ght.mtc.common.network.packets.RequestSitePacket;
import com.m1ght.mtc.common.network.packets.SearchResultsPacket;
import com.m1ght.mtc.common.network.packets.SearchSitesPacket;
import com.m1ght.mtc.common.network.packets.DesktopStateSyncPacket;
import com.m1ght.mtc.common.network.packets.ReleaseComputerPacket;
import com.m1ght.mtc.common.network.packets.SiteResponsePacket;
import com.m1ght.mtc.common.network.packets.SetupAccountPacket;
import com.m1ght.mtc.common.network.packets.SyncDesktopStatePacket;
import com.m1ght.mtc.common.network.packets.SyncFileSystemPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public class MTCNetwork {

    // Версия протокола — если изменится формат пакетов, меняем тут
    private static final String PROTOCOL_VERSION = "1";

    // Канал для отправки пакетов
    public static SimpleChannel CHANNEL;

    public static void register() {
        CHANNEL = NetworkRegistry.newSimpleChannel(
                new ResourceLocation(MTC.MOD_ID, "main"),
                () -> PROTOCOL_VERSION,
                PROTOCOL_VERSION::equals,
                PROTOCOL_VERSION::equals
        );

        // Регистрируем пакет синхронизации FileSystem (Клиент → Сервер)
        CHANNEL.registerMessage(
                0,
                SyncFileSystemPacket.class,
                SyncFileSystemPacket::encode,
                SyncFileSystemPacket::decode,
                SyncFileSystemPacket::handle
        );

        // Публикация сайта (Клиент → Сервер)
        CHANNEL.registerMessage(
                1,
                PublishSitePacket.class,
                PublishSitePacket::encode,
                PublishSitePacket::decode,
                PublishSitePacket::handle
        );

        // Запрос сайта по адресу (Клиент → Сервер)
        CHANNEL.registerMessage(
                2,
                RequestSitePacket.class,
                RequestSitePacket::encode,
                RequestSitePacket::decode,
                RequestSitePacket::handle
        );

        // Ответ с данными сайта (Сервер → Клиент)
        CHANNEL.registerMessage(
                3,
                SiteResponsePacket.class,
                SiteResponsePacket::encode,
                SiteResponsePacket::decode,
                SiteResponsePacket::handle
        );

        // Поиск сайтов по словам (Клиент → Сервер)
        CHANNEL.registerMessage(
                4,
                SearchSitesPacket.class,
                SearchSitesPacket::encode,
                SearchSitesPacket::decode,
                SearchSitesPacket::handle
        );

        // Результаты поиска (Сервер → Клиент)
        CHANNEL.registerMessage(
                5,
                SearchResultsPacket.class,
                SearchResultsPacket::encode,
                SearchResultsPacket::decode,
                SearchResultsPacket::handle
        );

        // Снимок состояния рабочего стола (Клиент → Сервер)
        CHANNEL.registerMessage(
                6,
                SyncDesktopStatePacket.class,
                SyncDesktopStatePacket::encode,
                SyncDesktopStatePacket::decode,
                SyncDesktopStatePacket::handle
        );
        CHANNEL.registerMessage(
                7,
                ReleaseComputerPacket.class,
                ReleaseComputerPacket::encode,
                ReleaseComputerPacket::decode,
                ReleaseComputerPacket::handle
        );
        CHANNEL.registerMessage(
                8,
                DesktopStateSyncPacket.class,
                DesktopStateSyncPacket::encode,
                DesktopStateSyncPacket::decode,
                DesktopStateSyncPacket::handle
        );
        CHANNEL.registerMessage(
                9,
                SetupAccountPacket.class,
                SetupAccountPacket::encode,
                SetupAccountPacket::decode,
                SetupAccountPacket::handle
        );
    }
}
