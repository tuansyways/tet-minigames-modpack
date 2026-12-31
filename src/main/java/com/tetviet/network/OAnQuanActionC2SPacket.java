package com.tetviet.network;

import com.tetviet.minigame.oanquan.OAnQuanBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record OAnQuanActionC2SPacket(BlockPos pos, int action, int cell, int dir) {
    public static void encode(OAnQuanActionC2SPacket m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
        buf.writeVarInt(m.action);
        buf.writeVarInt(m.cell);
        buf.writeVarInt(m.dir);
    }

    public static OAnQuanActionC2SPacket decode(FriendlyByteBuf buf) {
        return new OAnQuanActionC2SPacket(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(OAnQuanActionC2SPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sp = ctx.getSender();
            if (sp != null && sp.level().isLoaded(msg.pos) && sp.level().getBlockEntity(msg.pos) instanceof OAnQuanBlockEntity be) {
                be.handleAction(sp, msg.action, msg.cell, msg.dir);
            }
        });
        ctx.setPacketHandled(true);
    }
}
