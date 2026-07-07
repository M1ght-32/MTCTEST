// src/main/java/com/m1ght/mtc/common/network/packets/RequestSitePacket.java

package com.m1ght.mtc.common.network.packets;

import com.m1ght.mtc.common.blockentities.ComputerBlockEntity;
import com.m1ght.mtc.common.internet.SiteData;
import com.m1ght.mtc.common.network.MTCNetwork;
import com.m1ght.mtc.common.network.MTCPacketHelper;
import com.m1ght.mtc.server.data.InternetSystem;
import com.m1ght.mtc.util.MTCConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/**
 * Клиент → Сервер: запросить сайт по адресу.
 * Сервер ищет сайт в InternetSystem и шлёт назад SiteResponsePacket.
 */
public class RequestSitePacket {

    private final BlockPos computerPos;
    private final String   address;

    public RequestSitePacket(BlockPos computerPos, String address) {
        this.computerPos = computerPos;
        this.address     = address;
    }

    public static void encode(RequestSitePacket p, FriendlyByteBuf buf) {
        buf.writeBlockPos(p.computerPos);
        buf.writeUtf(p.address, MTCConstants.MAX_SITE_ADDRESS_LENGTH);
    }

    public static RequestSitePacket decode(FriendlyByteBuf buf) {
        BlockPos pos   = buf.readBlockPos();
        String address = buf.readUtf(MTCConstants.MAX_SITE_ADDRESS_LENGTH);
        return new RequestSitePacket(pos, address);
    }

    public static void handle(RequestSitePacket p,
                              Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ComputerBlockEntity comp =
                    MTCPacketHelper.resolveComputer(ctx, p.computerPos);
            if (comp == null) return;

            ServerPlayer sender = ctx.getSender();
            if (sender == null) return;

            String addr = MTCConstants.sanitizeAddress(p.address);
            InternetSystem net = InternetSystem.get(sender.serverLevel());
            SiteData site = net.getSite(addr);

            // Отправляем ответ обратно конкретному игроку.
            // Если сайт не найден — found=false, остальные поля пустые.
            SiteResponsePacket response = (site != null)
                    ? new SiteResponsePacket(true, site.getAddress(),
                    site.getTitle(), site.getContent())
                    : new SiteResponsePacket(false, addr, "", "");

            MTCNetwork.CHANNEL.send(
                    PacketDistributor.PLAYER.with(() -> sender),
                    response
            );
        });
        ctx.setPacketHandled(true);
    }
}
