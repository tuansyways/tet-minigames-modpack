package com.tetviet.network;

import com.tetviet.client.ClientPacketHandlers;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record XiangqiStateS2CPacket(
        BlockPos pos, boolean openScreen, boolean vsBot, int mySeat, int currentTurn,
        boolean inCheck, boolean finished, int winner,
        int lastFromR, int lastFromC, int lastToR, int lastToC,
        int lastMovedPiece, int lastCapturedPiece,
        int[] board, String redName, String blackName, String statusMessage
) {
    public static void encode(XiangqiStateS2CPacket m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
        buf.writeBoolean(m.openScreen);
        buf.writeBoolean(m.vsBot);
        buf.writeVarInt(m.mySeat); buf.writeVarInt(m.currentTurn);
        buf.writeBoolean(m.inCheck); buf.writeBoolean(m.finished); buf.writeVarInt(m.winner);
        buf.writeVarInt(m.lastFromR); buf.writeVarInt(m.lastFromC);
        buf.writeVarInt(m.lastToR); buf.writeVarInt(m.lastToC);
        buf.writeVarInt(m.lastMovedPiece); buf.writeVarInt(m.lastCapturedPiece);
        for (int i = 0; i < 90; i++) buf.writeVarInt(m.board[i]);
        buf.writeUtf(m.redName, 64);
        buf.writeUtf(m.blackName, 64);
        buf.writeUtf(m.statusMessage, 256);
    }

    public static XiangqiStateS2CPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        boolean open = buf.readBoolean(), vsBot = buf.readBoolean();
        int mySeat = buf.readVarInt(), turn = buf.readVarInt();
        boolean inCheck = buf.readBoolean(), fin = buf.readBoolean(); int win = buf.readVarInt();
        int fr = buf.readVarInt(), fc = buf.readVarInt(), tr = buf.readVarInt(), tc = buf.readVarInt();
        int mp = buf.readVarInt(), cp = buf.readVarInt();
        int[] b = new int[90];
        for (int i = 0; i < 90; i++) b[i] = buf.readVarInt();
        return new XiangqiStateS2CPacket(pos, open, vsBot, mySeat, turn, inCheck, fin, win,
                fr, fc, tr, tc, mp, cp, b, buf.readUtf(64), buf.readUtf(64), buf.readUtf(256));
    }

    public static void handle(XiangqiStateS2CPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.handleXiangqiState(msg)));
        ctx.setPacketHandled(true);
    }
}
