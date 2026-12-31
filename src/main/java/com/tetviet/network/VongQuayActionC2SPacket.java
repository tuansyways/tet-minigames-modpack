package com.tetviet.network;

import com.tetviet.minigame.vongquay.VongQuayBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record VongQuayActionC2SPacket(BlockPos pos, int action) {
    public static void encode(VongQuayActionC2SPacket m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
        buf.writeVarInt(m.action);
    }

    public static VongQuayActionC2SPacket decode(FriendlyByteBuf buf) {
        return new VongQuayActionC2SPacket(buf.readBlockPos(), buf.readVarInt());
    }

    public static void handle(VongQuayActionC2SPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sp = ctx.getSender();
            if (sp != null && sp.level().isLoaded(msg.pos) && sp.level().getBlockEntity(msg.pos) instanceof VongQuayBlockEntity be) {
                be.handleAction(sp, msg.action);
            }
        });
        ctx.setPacketHandled(true);
    }
}
