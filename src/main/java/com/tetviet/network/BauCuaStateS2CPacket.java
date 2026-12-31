package com.tetviet.network;

import com.tetviet.client.ClientPacketHandlers;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record BauCuaStateS2CPacket(
        BlockPos pos,
        boolean openScreen,
        int currencyMode,
        int funPoints,
        int[] bets,
        int[] lastDice,
        String statusMessage
) {
    public static void encode(BauCuaStateS2CPacket m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
        buf.writeBoolean(m.openScreen);
        buf.writeVarInt(m.currencyMode);
        buf.writeVarInt(m.funPoints);
        for (int i = 0; i < 6; i++) buf.writeVarInt(m.bets[i]);
        for (int i = 0; i < 3; i++) buf.writeVarInt(m.lastDice[i]);
        buf.writeUtf(m.statusMessage, 256);
    }

    public static BauCuaStateS2CPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        boolean open = buf.readBoolean();
        int curr = buf.readVarInt();
        int pts = buf.readVarInt();
        int[] bets = new int[6];
        for (int i = 0; i < 6; i++) bets[i] = buf.readVarInt();
        int[] dice = new int[3];
        for (int i = 0; i < 3; i++) dice[i] = buf.readVarInt();
        String msg = buf.readUtf(256);
        return new BauCuaStateS2CPacket(pos, open, curr, pts, bets, dice, msg);
    }

    public static void handle(BauCuaStateS2CPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.handleBauCuaState(msg)));
        ctx.setPacketHandled(true);
    }
}
