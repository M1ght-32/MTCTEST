// src/main/java/com/m1ght/mtc/common/network/packets/ReleaseComputerPacket.java

package com.m1ght.mtc.common.network.packets;

import com.m1ght.mtc.common.blockentities.ComputerBlockEntity;
import com.m1ght.mtc.common.network.MTCPacketHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Клиент → Сервер: освободить компьютер (игрок вышел из GUI).
 * Снимает «замок», чтобы им мог воспользоваться другой игрок.
 */
public class ReleaseComputerPacket {

    private final BlockPos computerPos;

    public ReleaseComputerPacket(BlockPos computerPos) {
        this.computerPos = computerPos;
    }

    public static void encode(ReleaseComputerPacket p, FriendlyByteBuf buf) {
        buf.writeBlockPos(p.computerPos);
    }

    public static ReleaseComputerPacket decode(FriendlyByteBuf buf) {
        return new ReleaseComputerPacket(buf.readBlockPos());
    }

    public static void handle(ReleaseComputerPacket p,
                              Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ComputerBlockEntity comp =
                    MTCPacketHelper.resolveComputer(ctx, p.computerPos);
            if (comp == null) return;
            ServerPlayer sender = ctx.getSender();
            if (sender == null) return;
            comp.release(sender.getUUID());
        });
        ctx.setPacketHandled(true);
    }
}
