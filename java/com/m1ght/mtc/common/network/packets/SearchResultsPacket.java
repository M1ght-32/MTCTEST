// src/main/java/com/m1ght/mtc/common/network/packets/SearchResultsPacket.java

package com.m1ght.mtc.common.network.packets;

import com.m1ght.mtc.client.internet.BrowserInbox;
import com.m1ght.mtc.server.data.InternetSystem;
import com.m1ght.mtc.util.MTCConstants;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Сервер → Клиент: результаты поиска сайтов.
 * Доставляются в BrowserInbox, откуда их забирает окно браузера.
 */
public class SearchResultsPacket {

    private final String query;
    private final List<InternetSystem.SearchHit> hits;

    public SearchResultsPacket(String query, List<InternetSystem.SearchHit> hits) {
        this.query = query;
        this.hits  = hits;
    }

    public static void encode(SearchResultsPacket p, FriendlyByteBuf buf) {
        buf.writeUtf(p.query, MTCConstants.MAX_SITE_TITLE_LENGTH);
        buf.writeVarInt(p.hits.size());
        for (InternetSystem.SearchHit h : p.hits) {
            buf.writeUtf(h.address(), MTCConstants.MAX_SITE_ADDRESS_LENGTH);
            buf.writeUtf(h.title(),   MTCConstants.MAX_SITE_TITLE_LENGTH);
            buf.writeUtf(h.snippet(), 256);
        }
    }

    public static SearchResultsPacket decode(FriendlyByteBuf buf) {
        String query = buf.readUtf(MTCConstants.MAX_SITE_TITLE_LENGTH);
        int count    = buf.readVarInt();
        List<InternetSystem.SearchHit> hits = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String addr  = buf.readUtf(MTCConstants.MAX_SITE_ADDRESS_LENGTH);
            String title = buf.readUtf(MTCConstants.MAX_SITE_TITLE_LENGTH);
            String snip  = buf.readUtf(256);
            hits.add(new InternetSystem.SearchHit(addr, title, snip));
        }
        return new SearchResultsPacket(query, hits);
    }

    public static void handle(SearchResultsPacket p,
                              Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        BrowserInbox.deliverSearch(p.query, p.hits)));
        ctx.setPacketHandled(true);
    }
}
