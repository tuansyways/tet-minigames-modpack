package com.tetviet.network;

import com.tetviet.minigame.uno.UnoTableBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record UnoActionC2SPacket(BlockPos pos, int actionType, int arg1, int arg2) {

    public static void encode(UnoActionC2SPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeVarInt(msg.actionType);
        buf.writeVarInt(msg.arg1);
        buf.writeVarInt(msg.arg2);
    }

    public static UnoActionC2SPacket decode(FriendlyByteBuf buf) {
        return new UnoActionC2SPacket(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(UnoActionC2SPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) return;
            if (player.distanceToSqr(msg.pos.getX() + 0.5, msg.pos.getY() + 0.5, msg.pos.getZ() + 0.5) > 256.0D) return;
            if (player.level().getBlockEntity(msg.pos) instanceof UnoTableBlockEntity be) {
                be.handleAction(player, msg.actionType, msg.arg1, msg.arg2);
            }
        });
        ctx.setPacketHandled(true);
    }
}
