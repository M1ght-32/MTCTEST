// src/main/java/com/m1ght/mtc/common/network/packets/SyncFileSystemPacket.java

package com.m1ght.mtc.common.network.packets;

import com.m1ght.mtc.common.blockentities.ComputerBlockEntity;
import com.m1ght.mtc.common.filesystem.FileSystem;
import com.m1ght.mtc.common.network.MTCPacketHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class SyncFileSystemPacket {

    // ============================================================
    // ДАННЫЕ ПАКЕТА
    // ============================================================

    // Позиция компьютера
    private final BlockPos computerPos;

    // Сериализованная FileSystem
    private final CompoundTag fileSystemNBT;

    // ============================================================
    // КОНСТРУКТОР
    // ============================================================

    public SyncFileSystemPacket(BlockPos computerPos, CompoundTag fileSystemNBT) {
        this.computerPos   = computerPos;
        this.fileSystemNBT = fileSystemNBT;
    }

    // ============================================================
    // СЕРИАЛИЗАЦИЯ — запись в буфер
    // ============================================================

    public static void encode(SyncFileSystemPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.computerPos);
        buf.writeNbt(packet.fileSystemNBT);
    }

    // ============================================================
    // ДЕСЕРИАЛИЗАЦИЯ — чтение из буфера
    // ============================================================

    public static SyncFileSystemPacket decode(FriendlyByteBuf buf) {
        BlockPos    pos   = buf.readBlockPos();
        CompoundTag nbt   = buf.readNbt();
        return new SyncFileSystemPacket(pos, nbt);
    }

    // ============================================================
    // ОБРАБОТКА НА СЕРВЕРЕ
    // ============================================================

    public static void handle(SyncFileSystemPacket packet,
                              Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context ctx = contextSupplier.get();

        // Выполняем на серверном потоке
        ctx.enqueueWork(() -> {
            // Битый/пустой пакет — молча игнорируем (защита от NPE-краша сервера)
            if (packet.fileSystemNBT == null) return;

            // Единая валидация: отправитель, чанк, дистанция, тип блока
            ComputerBlockEntity comp =
                    MTCPacketHelper.resolveComputer(ctx, packet.computerPos);
            if (comp == null) return;

            // Загружаем ФС из NBT с защитными лимитами (глубина, длина имён,
            // размер контента). При нарушении вернётся null — не трогаем сервер.
            FileSystem fs = FileSystem.fromNBTSafe(packet.fileSystemNBT);
            if (fs == null) return;

            comp.setFileSystem(fs);
            comp.setChanged();
        });

        ctx.setPacketHandled(true);
    }
}
