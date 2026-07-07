// src/main/java/com/m1ght/mtc/common/network/packets/PublishSitePacket.java

package com.m1ght.mtc.common.network.packets;

import com.m1ght.mtc.common.blockentities.ComputerBlockEntity;
import com.m1ght.mtc.common.internet.SiteData;
import com.m1ght.mtc.common.network.MTCPacketHelper;
import com.m1ght.mtc.server.data.InternetSystem;
import com.m1ght.mtc.util.MTCConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Клиент → Сервер: опубликовать (или обновить) сайт во внутреннем интернете.
 *
 * Источник контента — .site файл на компьютере игрока. Сервер проверяет права,
 * лимиты и владельца адреса, после чего записывает сайт в мировой InternetSystem.
 */
public class PublishSitePacket {

    private final BlockPos computerPos;
    private final String   address;
    private final String   title;
    private final String   content;

    public PublishSitePacket(BlockPos computerPos, String address,
                             String title, String content) {
        this.computerPos = computerPos;
        this.address     = address;
        this.title       = title;
        this.content     = content;
    }

    // ============================================================
    // СЕРИАЛИЗАЦИЯ
    // ============================================================

    public static void encode(PublishSitePacket p, FriendlyByteBuf buf) {
        buf.writeBlockPos(p.computerPos);
        buf.writeUtf(p.address, MTCConstants.MAX_SITE_ADDRESS_LENGTH);
        buf.writeUtf(p.title,   MTCConstants.MAX_SITE_TITLE_LENGTH);
        buf.writeUtf(p.content, MTCConstants.MAX_SITE_CONTENT_LENGTH);
    }

    public static PublishSitePacket decode(FriendlyByteBuf buf) {
        BlockPos pos     = buf.readBlockPos();
        // Лимиты при чтении защищают сервер от слишком больших строк
        String address   = buf.readUtf(MTCConstants.MAX_SITE_ADDRESS_LENGTH);
        String title     = buf.readUtf(MTCConstants.MAX_SITE_TITLE_LENGTH);
        String content   = buf.readUtf(MTCConstants.MAX_SITE_CONTENT_LENGTH);
        return new PublishSitePacket(pos, address, title, content);
    }

    // ============================================================
    // ОБРАБОТКА НА СЕРВЕРЕ
    // ============================================================

    public static void handle(PublishSitePacket p,
                              Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            // Единая валидация: отправитель, чанк, дистанция, тип блока
            ComputerBlockEntity comp =
                    MTCPacketHelper.resolveComputer(ctx, p.computerPos);
            if (comp == null) return;

            ServerPlayer sender = ctx.getSender();
            if (sender == null) return;

            // Чистим и проверяем адрес
            String addr = MTCConstants.sanitizeAddress(p.address);
            if (addr.isEmpty()) {
                sender.sendSystemMessage(
                        Component.literal("§cНедопустимый адрес сайта."));
                return;
            }

            // Обрезаем заголовок/контент по лимитам (на всякий случай)
            String title = p.title.length() > MTCConstants.MAX_SITE_TITLE_LENGTH
                    ? p.title.substring(0, MTCConstants.MAX_SITE_TITLE_LENGTH)
                    : p.title;
            String content = p.content.length() > MTCConstants.MAX_SITE_CONTENT_LENGTH
                    ? p.content.substring(0, MTCConstants.MAX_SITE_CONTENT_LENGTH)
                    : p.content;

            InternetSystem net = InternetSystem.get(sender.serverLevel());

            // Владелец сайта — игрок (идентичность через UUID игрока-публикатора)
            SiteData site = new SiteData(
                    addr, title, content,
                    SiteData.OwnerType.PLAYER,
                    sender.getUUID().toString()
            );

            boolean ok = net.publishSite(site);
            sender.sendSystemMessage(ok
                    ? Component.literal("§aСайт опубликован: " + addr)
                    : Component.literal("§cАдрес " + addr + " уже занят другим игроком."));
        });
        ctx.setPacketHandled(true);
    }
}
