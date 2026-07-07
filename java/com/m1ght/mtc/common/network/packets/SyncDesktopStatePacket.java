// src/main/java/com/m1ght/mtc/common/network/packets/SyncDesktopStatePacket.java

package com.m1ght.mtc.common.network.packets;

import com.m1ght.mtc.common.blockentities.ComputerBlockEntity;
import com.m1ght.mtc.common.network.MTCPacketHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Клиент → Сервер: сохранить снимок состояния рабочего стола (открытые окна).
 * Хранится в ComputerBlockEntity, переживает рестарт и работает в мультиплеере.
 */
public class SyncDesktopStatePacket {

    private final BlockPos    computerPos;
    private final CompoundTag state;

    public SyncDesktopStatePacket(BlockPos computerPos, CompoundTag state) {
        this.computerPos = computerPos;
        this.state       = state;
    }

    public static void encode(SyncDesktopStatePacket p, FriendlyByteBuf buf) {
        buf.writeBlockPos(p.computerPos);
        buf.writeNbt(p.state);
    }

    public static SyncDesktopStatePacket decode(FriendlyByteBuf buf) {
        BlockPos pos    = buf.readBlockPos();
        CompoundTag nbt = buf.readNbt();
        return new SyncDesktopStatePacket(pos, nbt);
    }

    public static void handle(SyncDesktopStatePacket p,
                              Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            if (p.state == null) return;
            ComputerBlockEntity comp =
                    MTCPacketHelper.resolveComputer(ctx, p.computerPos);
            if (comp == null) return;
            comp.setDesktopState(p.state);
        });
        ctx.setPacketHandled(true);
    }
}
