// src/main/java/com/m1ght/mtc/common/network/MTCPacketHelper.java

package com.m1ght.mtc.common.network;

import com.m1ght.mtc.common.blockentities.ComputerBlockEntity;
import com.m1ght.mtc.util.MTCConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Единая точка валидации входящих пакетов (Клиент → Сервер).
 *
 * Все пакеты, работающие с компьютером по позиции, должны проходить через
 * {@link #resolveComputer}. Это исключает дублирование проверок и гарантирует,
 * что ни один будущий пакет (браузер, почта, CMD) не забудет защиту от подделки.
 */
public final class MTCPacketHelper {

    private MTCPacketHelper() {}

    /**
     * Безопасно получает ComputerBlockEntity для пакета.
     *
     * Проверяет: отправитель существует, чанк загружен, игрок рядом с ПК,
     * и что по позиции действительно компьютер. Если любая проверка не прошла —
     * возвращает null (пакет нужно молча проигнорировать).
     */
    @Nullable
    public static ComputerBlockEntity resolveComputer(
            NetworkEvent.Context ctx, BlockPos computerPos) {

        // 1. Отправитель обязан существовать (это серверная сторона)
        ServerPlayer sender = ctx.getSender();
        if (sender == null) return null;

        // 2. Позиция должна быть валидной (защита от мусора в пакете)
        if (computerPos == null) return null;

        ServerLevel level = sender.serverLevel();

        // 3. Чанк с компьютером должен быть загружен
        if (!level.isLoaded(computerPos)) return null;

        // 4. Игрок должен быть рядом — защита от пакетов с произвольной позицией
        if (!isWithinReach(sender, computerPos)) return null;

        // 5. По позиции должен быть именно компьютер
        BlockEntity be = level.getBlockEntity(computerPos);
        if (be instanceof ComputerBlockEntity comp) {
            return comp;
        }
        return null;
    }

    /** Игрок в пределах допустимой дистанции взаимодействия с блоком? */
    public static boolean isWithinReach(ServerPlayer player, BlockPos pos) {
        double dx = pos.getX() + 0.5;
        double dy = pos.getY() + 0.5;
        double dz = pos.getZ() + 0.5;
        return player.distanceToSqr(dx, dy, dz)
                <= MTCConstants.MAX_INTERACT_DISTANCE_SQR;
    }
}
