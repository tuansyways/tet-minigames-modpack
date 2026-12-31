package com.tetviet.network;

import com.tetviet.client.ClientPacketHandlers;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public record OAnQuanStateS2CPacket(
        BlockPos pos,
        boolean openScreen,
        boolean vsBot,
        int mySeat,
        int currentTurn,
        boolean finished,
        int[] dan,
        boolean[] hasQuan,
        int[] score,
        int highlightCell,
        int lastEatenPoints,
        List<Integer> trail,
        String name0,
        String name1,
        String statusMessage
) {
    public static void encode(OAnQuanStateS2CPacket m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
        buf.writeBoolean(m.openScreen);
        buf.writeBoolean(m.vsBot);
        buf.writeVarInt(m.mySeat);
        buf.writeVarInt(m.currentTurn);
        buf.writeBoolean(m.finished);
        for (int i = 0; i < 12; i++) buf.writeVarInt(m.dan[i]);
        for (int i = 0; i < 12; i++) buf.writeBoolean(m.hasQuan[i]);
        buf.writeVarInt(m.score[0]);
        buf.writeVarInt(m.score[1]);
        buf.writeVarInt(m.highlightCell);
        buf.writeVarInt(m.lastEatenPoints);
        buf.writeVarInt(m.trail.size());
        for (int step : m.trail) buf.writeVarInt(step);
        buf.writeUtf(m.name0, 64);
        buf.writeUtf(m.name1, 64);
        buf.writeUtf(m.statusMessage, 256);
    }

    public static OAnQuanStateS2CPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        boolean open = buf.readBoolean();
        boolean vsBot = buf.readBoolean();
        int mySeat = buf.readVarInt();
        int turn = buf.readVarInt();
        boolean fin = buf.readBoolean();
        int[] dan = new int[12];
        for (int i = 0; i < 12; i++) dan[i] = buf.readVarInt();
        boolean[] quan = new boolean[12];
        for (int i = 0; i < 12; i++) quan[i] = buf.readBoolean();
        int[] score = {buf.readVarInt(), buf.readVarInt()};
        int hi = buf.readVarInt();
        int eaten = buf.readVarInt();
        int tLen = buf.readVarInt();
        List<Integer> trail = new ArrayList<>(tLen);
        for (int i = 0; i < tLen; i++) trail.add(buf.readVarInt());
        String n0 = buf.readUtf(64);
        String n1 = buf.readUtf(64);
        String msg = buf.readUtf(256);
        return new OAnQuanStateS2CPacket(pos, open, vsBot, mySeat, turn, fin, dan, quan, score, hi, eaten, trail, n0, n1, msg);
    }

    public static void handle(OAnQuanStateS2CPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.handleOAnQuanState(msg)));
        ctx.setPacketHandled(true);
    }
}
