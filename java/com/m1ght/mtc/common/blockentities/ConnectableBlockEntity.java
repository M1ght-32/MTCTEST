package com.m1ght.mtc.common.blockentities;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public abstract class ConnectableBlockEntity extends BlockEntity {

    @Nullable
    protected BlockPos connectedTo = null;

    public ConnectableBlockEntity(BlockEntityType<?> type,
                                  BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public boolean isConnected() {
        return connectedTo != null;
    }

    @Nullable
    public BlockPos getConnectedPos() {
        return connectedTo;
    }

    public void connectTo(BlockPos pos) {
        this.connectedTo = pos;
        setChanged();
        sync();
    }

    public void disconnect() {
        this.connectedTo = null;
        setChanged();
        sync();
    }

    /**
     * Проверяет валидность connectedTo.
     * Переопределяется в наследниках для проверки конкретного типа блока.
     */
    public void validateConnection() {
        if (connectedTo == null) return;
        if (level == null) return;
        // Валидация меняет состояние — только на сервере (избегаем рассинхрона с клиентом)
        if (level.isClientSide()) return;
        if (!level.isLoaded(connectedTo)) return;

        BlockEntity be = level.getBlockEntity(connectedTo);
        if (!isValidConnection(be)) {
            disconnect();
        }
    }

    /**
     * Переопределяется в наследниках.
     * Возвращает true если be — правильный тип блока для соединения.
     */
    protected boolean isValidConnection(@Nullable BlockEntity be) {
        return be instanceof ConnectableBlockEntity;
    }

    public void sync() {
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    // ============================================================
    // КЛИЕНТСКИЙ РЕЕСТР (для оптимизации рендера проводов/разъёмов)
    // ============================================================

    @Override
    public void onLoad() {
        super.onLoad();
        // Регистрируемся в клиентском реестре, чтобы рендер не сканировал мир.
        // Через DistExecutor — на выделённом сервере клиентский класс не грузится.
        if (level != null && level.isClientSide()) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                    net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> com.m1ght.mtc.client.ConnectableRegistry.add(this));
        }
    }

    @Override
    public void setRemoved() {
        if (level != null && level.isClientSide()) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(
                    net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> com.m1ght.mtc.client.ConnectableRegistry.remove(this));
        }
        super.setRemoved();
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (connectedTo != null) {
            tag.putInt("ConnectedX", connectedTo.getX());
            tag.putInt("ConnectedY", connectedTo.getY());
            tag.putInt("ConnectedZ", connectedTo.getZ());
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("ConnectedX")) {
            connectedTo = new BlockPos(
                    tag.getInt("ConnectedX"),
                    tag.getInt("ConnectedY"),
                    tag.getInt("ConnectedZ")
            );
        } else {
            connectedTo = null;
        }
    }
}
