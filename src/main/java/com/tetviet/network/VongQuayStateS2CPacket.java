package com.tetviet.network;

import com.tetviet.client.ClientPacketHandlers;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record VongQuayStateS2CPacket(
        BlockPos pos,
        boolean openScreen,
        boolean animateSpin,
        boolean freeMode,
        int targetSlice,
        String statusMessage
) {
    public static void encode(VongQuayStateS2CPacket m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
        buf.writeBoolean(m.openScreen);
        buf.writeBoolean(m.animateSpin);
        buf.writeBoolean(m.freeMode);
        buf.writeVarInt(m.targetSlice);
        buf.writeUtf(m.statusMessage, 256);
    }

    public static VongQuayStateS2CPacket decode(FriendlyByteBuf buf) {
        return new VongQuayStateS2CPacket(buf.readBlockPos(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readVarInt(), buf.readUtf(256));
    }

    public static void handle(VongQuayStateS2CPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.handleVongQuayState(msg)));
        ctx.setPacketHandled(true);
    }
}
