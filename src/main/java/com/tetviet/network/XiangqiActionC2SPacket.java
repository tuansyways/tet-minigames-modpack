package com.tetviet.network;

import com.tetviet.minigame.xiangqi.XiangqiBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record XiangqiActionC2SPacket(BlockPos pos, int action, int fr, int fc, int tr, int tc) {
    public static void encode(XiangqiActionC2SPacket m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
        buf.writeVarInt(m.action);
        buf.writeVarInt(m.fr); buf.writeVarInt(m.fc);
        buf.writeVarInt(m.tr); buf.writeVarInt(m.tc);
    }

    public static XiangqiActionC2SPacket decode(FriendlyByteBuf buf) {
        return new XiangqiActionC2SPacket(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(XiangqiActionC2SPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sp = ctx.getSender();
            if (sp != null && sp.level().isLoaded(msg.pos) && sp.level().getBlockEntity(msg.pos) instanceof XiangqiBlockEntity be) {
                be.handleAction(sp, msg.action, msg.fr, msg.fc, msg.tr, msg.tc);
            }
        });
        ctx.setPacketHandled(true);
    }
}
