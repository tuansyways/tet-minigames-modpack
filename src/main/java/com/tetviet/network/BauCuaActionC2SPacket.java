package com.tetviet.network;

import com.tetviet.minigame.baucua.BauCuaBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record BauCuaActionC2SPacket(BlockPos pos, int action, int mascotIndex) {
    public static void encode(BauCuaActionC2SPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeVarInt(msg.action);
        buf.writeVarInt(msg.mascotIndex);
    }

    public static BauCuaActionC2SPacket decode(FriendlyByteBuf buf) {
        return new BauCuaActionC2SPacket(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(BauCuaActionC2SPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sp = ctx.getSender();
            if (sp != null && sp.level().isLoaded(msg.pos)) {
                if (sp.level().getBlockEntity(msg.pos) instanceof BauCuaBlockEntity be) {
                    be.handleAction(sp, msg.action, msg.mascotIndex);
                }
            }
        });
        ctx.setPacketHandled(true);
    }
}
