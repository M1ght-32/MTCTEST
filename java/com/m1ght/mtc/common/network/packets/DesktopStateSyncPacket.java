// src/main/java/com/m1ght/mtc/common/network/packets/DesktopStateSyncPacket.java

package com.m1ght.mtc.common.network.packets;

import com.m1ght.mtc.client.DesktopObserverCache;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Сервер → Клиент: общий снимок состояния рабочего стола компьютера.
 *
 * Рассылается всем игрокам, видящим чанк с компьютером, чтобы монитор у всех
 * показывал ОДНО И ТО ЖЕ (общий рабочий стол). Доставляется в наблюдательный
 * кеш на клиенте.
 */
public class DesktopStateSyncPacket {

    private final BlockPos    computerPos;
    private final int         version;
    private final CompoundTag state;

    public DesktopStateSyncPacket(BlockPos computerPos, int version, CompoundTag state) {
        this.computerPos = computerPos;
        this.version     = version;
        this.state       = state;
    }

    public static void encode(DesktopStateSyncPacket p, FriendlyByteBuf buf) {
        buf.writeBlockPos(p.computerPos);
        buf.writeVarInt(p.version);
        buf.writeNbt(p.state);
    }

    public static DesktopStateSyncPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        int ver      = buf.readVarInt();
        CompoundTag s = buf.readNbt();
        return new DesktopStateSyncPacket(pos, ver, s);
    }

    public static void handle(DesktopStateSyncPacket p,
                              Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        DesktopObserverCache.accept(
                                p.computerPos, p.version,
                                p.state != null ? p.state : new CompoundTag())));
        ctx.setPacketHandled(true);
    }
}
