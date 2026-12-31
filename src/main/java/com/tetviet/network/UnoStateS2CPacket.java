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

public record UnoStateS2CPacket(
        BlockPos pos,
        boolean openScreen,
        boolean allowStacking,
        int betMode,
        int phaseId,
        int mySeat,
        int activeSeat,
        int direction,
        int activeColor,
        int topDiscardUid,
        int prevDiscardUid,
        int drawPileCount,
        int pendingDraw,
        int drawnPlayableCardId,
        boolean canCallUno,
        int catchableSeat,
        int winnerSeat,
        int lastEventCode,
        int lastActorSeat,
        int lastEventValue,
        int eventSeq,
        List<String> seatNames,
        List<Integer> seatCardCounts,
        List<Boolean> seatIsBot,
        List<Boolean> seatCalledUno,
        List<Integer> myHand,
        List<Integer> playableCardUids,
        String statusMessage
) {
    public static void encode(UnoStateS2CPacket m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
        buf.writeBoolean(m.openScreen);
        buf.writeBoolean(m.allowStacking);
        buf.writeVarInt(m.betMode);
        buf.writeVarInt(m.phaseId);
        buf.writeVarInt(m.mySeat);
        buf.writeVarInt(m.activeSeat);
        buf.writeVarInt(m.direction);
        buf.writeVarInt(m.activeColor);
        buf.writeVarInt(m.topDiscardUid);
        buf.writeVarInt(m.prevDiscardUid);
        buf.writeVarInt(m.drawPileCount);
        buf.writeVarInt(m.pendingDraw);
        buf.writeVarInt(m.drawnPlayableCardId);
        buf.writeBoolean(m.canCallUno);
        buf.writeVarInt(m.catchableSeat);
        buf.writeVarInt(m.winnerSeat);
        buf.writeVarInt(m.lastEventCode);
        buf.writeVarInt(m.lastActorSeat);
        buf.writeVarInt(m.lastEventValue);
        buf.writeVarInt(m.eventSeq);

        buf.writeVarInt(m.seatNames.size());
        for (int i = 0; i < m.seatNames.size(); i++) {
            buf.writeUtf(m.seatNames.get(i), 64);
            buf.writeVarInt(m.seatCardCounts.get(i));
            buf.writeBoolean(m.seatIsBot.get(i));
            buf.writeBoolean(m.seatCalledUno.get(i));
        }

        buf.writeVarInt(m.myHand.size());
        for (int id : m.myHand) buf.writeVarInt(id);

        buf.writeVarInt(m.playableCardUids.size());
        for (int id : m.playableCardUids) buf.writeVarInt(id);

        buf.writeUtf(m.statusMessage, 256);
    }

    public static UnoStateS2CPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        boolean open = buf.readBoolean();
        boolean stack = buf.readBoolean();
        int bet = buf.readVarInt();
        int phase = buf.readVarInt();
        int mySeat = buf.readVarInt();
        int active = buf.readVarInt();
        int dir = buf.readVarInt();
        int color = buf.readVarInt();
        int topDiscard = buf.readVarInt();
        int prevDiscard = buf.readVarInt();
        int drawCount = buf.readVarInt();
        int pending = buf.readVarInt();
        int drawnPlayable = buf.readVarInt();
        boolean canUno = buf.readBoolean();
        int catchable = buf.readVarInt();
        int winner = buf.readVarInt();
        int evtCode = buf.readVarInt();
        int evtActor = buf.readVarInt();
        int evtVal = buf.readVarInt();
        int evtSeq = buf.readVarInt();

        int sCount = buf.readVarInt();
        List<String> names = new ArrayList<>(sCount);
        List<Integer> counts = new ArrayList<>(sCount);
        List<Boolean> bots = new ArrayList<>(sCount);
        List<Boolean> unoFlags = new ArrayList<>(sCount);
        for (int i = 0; i < sCount; i++) {
            names.add(buf.readUtf(64));
            counts.add(buf.readVarInt());
            bots.add(buf.readBoolean());
            unoFlags.add(buf.readBoolean());
        }

        int hSize = buf.readVarInt();
        List<Integer> hand = new ArrayList<>(hSize);
        for (int i = 0; i < hSize; i++) hand.add(buf.readVarInt());

        int pSize = buf.readVarInt();
        List<Integer> playable = new ArrayList<>(pSize);
        for (int i = 0; i < pSize; i++) playable.add(buf.readVarInt());

        String status = buf.readUtf(256);
        return new UnoStateS2CPacket(pos, open, stack, bet, phase, mySeat, active, dir, color,
                topDiscard, prevDiscard, drawCount, pending, drawnPlayable, canUno, catchable, winner,
                evtCode, evtActor, evtVal, evtSeq, names, counts, bots, unoFlags, hand, playable, status);
    }

    public static void handle(UnoStateS2CPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.handleUnoState(msg)));
        ctx.setPacketHandled(true);
    }
}
