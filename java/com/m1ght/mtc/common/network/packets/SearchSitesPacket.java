// src/main/java/com/m1ght/mtc/common/network/packets/SearchSitesPacket.java

package com.m1ght.mtc.common.network.packets;

import com.m1ght.mtc.common.blockentities.ComputerBlockEntity;
import com.m1ght.mtc.common.network.MTCNetwork;
import com.m1ght.mtc.common.network.MTCPacketHelper;
import com.m1ght.mtc.server.data.InternetSystem;
import com.m1ght.mtc.util.MTCConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.List;
import java.util.function.Supplier;

/**
 * Клиент → Сервер: поиск сайтов по ключевым словам.
 * Сервер ищет в InternetSystem и шлёт назад SearchResultsPacket.
 */
public class SearchSitesPacket {

    private static final int MAX_RESULTS = 20;

    private final BlockPos computerPos;
    private final String   query;

    public SearchSitesPacket(BlockPos computerPos, String query) {
        this.computerPos = computerPos;
        this.query       = query;
    }

    public static void encode(SearchSitesPacket p, FriendlyByteBuf buf) {
        buf.writeBlockPos(p.computerPos);
        buf.writeUtf(p.query, MTCConstants.MAX_SITE_TITLE_LENGTH);
    }

    public static SearchSitesPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        String q     = buf.readUtf(MTCConstants.MAX_SITE_TITLE_LENGTH);
        return new SearchSitesPacket(pos, q);
    }

    public static void handle(SearchSitesPacket p,
                              Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ComputerBlockEntity comp =
                    MTCPacketHelper.resolveComputer(ctx, p.computerPos);
            if (comp == null) return;

            ServerPlayer sender = ctx.getSender();
            if (sender == null) return;

            InternetSystem net = InternetSystem.get(sender.serverLevel());
            List<InternetSystem.SearchHit> hits = net.search(p.query, MAX_RESULTS);

            MTCNetwork.CHANNEL.send(
                    PacketDistributor.PLAYER.with(() -> sender),
                    new SearchResultsPacket(p.query, hits));
        });
        ctx.setPacketHandled(true);
    }
}
