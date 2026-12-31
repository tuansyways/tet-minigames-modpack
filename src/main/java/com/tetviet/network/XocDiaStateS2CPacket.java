package com.tetviet.network;

import com.tetviet.client.ClientPacketHandlers;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record XocDiaStateS2CPacket(
        BlockPos pos,
        boolean openScreen,
        int currencyMode,
        int funPoints,
        int[] bets,
        int[] lastDiscs,
        String statusMessage
) {
    public static void encode(XocDiaStateS2CPacket m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
        buf.writeBoolean(m.openScreen);
        buf.writeVarInt(m.currencyMode);
        buf.writeVarInt(m.funPoints);
        for (int i = 0; i < 6; i++) buf.writeVarInt(m.bets[i]);
        for (int i = 0; i < 4; i++) buf.writeVarInt(m.lastDiscs[i]);
        buf.writeUtf(m.statusMessage, 256);
    }

    public static XocDiaStateS2CPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        boolean open = buf.readBoolean();
        int curr = buf.readVarInt();
        int pts = buf.readVarInt();
        int[] bets = new int[6];
        for (int i = 0; i < 6; i++) bets[i] = buf.readVarInt();
        int[] discs = new int[4];
        for (int i = 0; i < 4; i++) discs[i] = buf.readVarInt();
        String msg = buf.readUtf(256);
        return new XocDiaStateS2CPacket(pos, open, curr, pts, bets, discs, msg);
    }

    public static void handle(XocDiaStateS2CPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.handleXocDiaState(msg)));
        ctx.setPacketHandled(true);
    }
}
