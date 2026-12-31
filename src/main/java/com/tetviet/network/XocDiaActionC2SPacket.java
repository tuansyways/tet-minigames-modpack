package com.tetviet.network;

import com.tetviet.minigame.xocdia.XocDiaBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record XocDiaActionC2SPacket(BlockPos pos, int action, int door) {
    public static void encode(XocDiaActionC2SPacket m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
        buf.writeVarInt(m.action);
        buf.writeVarInt(m.door);
    }

    public static XocDiaActionC2SPacket decode(FriendlyByteBuf buf) {
        return new XocDiaActionC2SPacket(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(XocDiaActionC2SPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sp = ctx.getSender();
            if (sp != null && sp.level().isLoaded(msg.pos) && sp.level().getBlockEntity(msg.pos) instanceof XocDiaBlockEntity be) {
                be.handleAction(sp, msg.action, msg.door);
            }
        });
        ctx.setPacketHandled(true);
    }
}
