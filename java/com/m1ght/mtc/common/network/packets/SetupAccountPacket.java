// src/main/java/com/m1ght/mtc/common/network/packets/SetupAccountPacket.java

package com.m1ght.mtc.common.network.packets;

import com.m1ght.mtc.common.blockentities.ComputerBlockEntity;
import com.m1ght.mtc.common.network.MTCPacketHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Клиент → Сервер: первичная настройка учётной записи компьютера (логин/пароль).
 *
 * Пароль привязан к КОМПЬЮТЕРУ, а не к игроку. Устанавливается только один раз,
 * при первом входе; сервер не даст переустановить, если пароль уже задан.
 */
public class SetupAccountPacket {

    private final BlockPos computerPos;
    private final String   login;
    private final String   password;

    public SetupAccountPacket(BlockPos computerPos, String login, String password) {
        this.computerPos = computerPos;
        this.login       = login;
        this.password    = password;
    }

    public static void encode(SetupAccountPacket p, FriendlyByteBuf buf) {
        buf.writeBlockPos(p.computerPos);
        buf.writeUtf(p.login, 64);
        buf.writeUtf(p.password, 64);
    }

    public static SetupAccountPacket decode(FriendlyByteBuf buf) {
        return new SetupAccountPacket(
                buf.readBlockPos(), buf.readUtf(64), buf.readUtf(64));
    }

    public static void handle(SetupAccountPacket p,
                              Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ComputerBlockEntity comp =
                    MTCPacketHelper.resolveComputer(ctx, p.computerPos);
            if (comp == null) return;
            // Разрешаем настройку только если пароль ещё не задан (защита от подмены)
            if (comp.isAccountSetup()) return;

            String login = p.login.trim();
            String pass  = p.password;
            if (login.isEmpty() || pass.length() < 4) return;

            comp.setupAccount(login, pass);
        });
        ctx.setPacketHandled(true);
    }
}
