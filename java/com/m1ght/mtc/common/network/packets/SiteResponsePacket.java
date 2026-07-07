// src/main/java/com/m1ght/mtc/common/network/packets/SiteResponsePacket.java

package com.m1ght.mtc.common.network.packets;

import com.m1ght.mtc.client.internet.BrowserInbox;
import com.m1ght.mtc.util.MTCConstants;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Сервер → Клиент: ответ на запрос сайта.
 *
 * Доставляется в BrowserInbox на клиенте, откуда окно браузера его забирает.
 */
public class SiteResponsePacket {

    private final boolean found;
    private final String  address;
    private final String  title;
    private final String  content;

    public SiteResponsePacket(boolean found, String address,
                              String title, String content) {
        this.found   = found;
        this.address = address;
        this.title   = title;
        this.content = content;
    }

    public static void encode(SiteResponsePacket p, FriendlyByteBuf buf) {
        buf.writeBoolean(p.found);
        buf.writeUtf(p.address, MTCConstants.MAX_SITE_ADDRESS_LENGTH);
        buf.writeUtf(p.title,   MTCConstants.MAX_SITE_TITLE_LENGTH);
        buf.writeUtf(p.content, MTCConstants.MAX_SITE_CONTENT_LENGTH);
    }

    public static SiteResponsePacket decode(FriendlyByteBuf buf) {
        boolean found  = buf.readBoolean();
        String address = buf.readUtf(MTCConstants.MAX_SITE_ADDRESS_LENGTH);
        String title   = buf.readUtf(MTCConstants.MAX_SITE_TITLE_LENGTH);
        String content = buf.readUtf(MTCConstants.MAX_SITE_CONTENT_LENGTH);
        return new SiteResponsePacket(found, address, title, content);
    }

    public static void handle(SiteResponsePacket p,
                              Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() ->
                // Обработка только на клиенте — кладём ответ в инбокс браузера
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        BrowserInbox.deliverSite(p.found, p.address, p.title, p.content))
        );
        ctx.setPacketHandled(true);
    }
}
