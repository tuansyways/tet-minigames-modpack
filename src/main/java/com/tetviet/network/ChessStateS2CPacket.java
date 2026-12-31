package com.tetviet.network;

import com.tetviet.client.ClientPacketHandlers;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ChessStateS2CPacket(
        BlockPos pos, boolean openScreen, boolean vsBot, int mySeat, int currentTurn,
        boolean inCheck, boolean finished, int winner,
        int castleMask, int epRow, int epCol,
        int lastFromR, int lastFromC, int lastToR, int lastToC,
        int lastMovedPiece, int lastCapturedPiece, boolean lastWasPromotion,
        int[] board, String whiteName, String blackName, String statusMessage
) {
    public static void encode(ChessStateS2CPacket m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
        buf.writeBoolean(m.openScreen);
        buf.writeBoolean(m.vsBot);
        buf.writeVarInt(m.mySeat); buf.writeVarInt(m.currentTurn);
        buf.writeBoolean(m.inCheck); buf.writeBoolean(m.finished); buf.writeVarInt(m.winner);
        buf.writeVarInt(m.castleMask); buf.writeVarInt(m.epRow); buf.writeVarInt(m.epCol);
        buf.writeVarInt(m.lastFromR); buf.writeVarInt(m.lastFromC);
        buf.writeVarInt(m.lastToR); buf.writeVarInt(m.lastToC);
        buf.writeVarInt(m.lastMovedPiece); buf.writeVarInt(m.lastCapturedPiece);
        buf.writeBoolean(m.lastWasPromotion);
        for (int i = 0; i < 64; i++) buf.writeVarInt(m.board[i]);
        buf.writeUtf(m.whiteName, 64);
        buf.writeUtf(m.blackName, 64);
        buf.writeUtf(m.statusMessage, 256);
    }

    public static ChessStateS2CPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        boolean open = buf.readBoolean(), vsBot = buf.readBoolean();
        int mySeat = buf.readVarInt(), turn = buf.readVarInt();
        boolean inCheck = buf.readBoolean(), fin = buf.readBoolean(); int win = buf.readVarInt();
        int cm = buf.readVarInt(), epR = buf.readVarInt(), epC = buf.readVarInt();
        int fr = buf.readVarInt(), fc = buf.readVarInt(), tr = buf.readVarInt(), tc = buf.readVarInt();
        int mp = buf.readVarInt(), cp = buf.readVarInt(); boolean promo = buf.readBoolean();
        int[] b = new int[64];
        for (int i = 0; i < 64; i++) b[i] = buf.readVarInt();
        return new ChessStateS2CPacket(pos, open, vsBot, mySeat, turn, inCheck, fin, win, cm, epR, epC,
                fr, fc, tr, tc, mp, cp, promo, b, buf.readUtf(64), buf.readUtf(64), buf.readUtf(256));
    }

    public static void handle(ChessStateS2CPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.handleChessState(msg)));
        ctx.setPacketHandled(true);
    }
}
