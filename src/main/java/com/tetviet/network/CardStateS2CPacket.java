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

public record CardStateS2CPacket(
        BlockPos pos,
        boolean openScreen,
        int modeId,
        boolean allowTanPassOn,
        int betMode,
        int phaseId,
        int mySeat,
        int activeSeat,
        int defenderSeat,
        int trumpCardId,
        int deckLeft,
        int baoMotSeat,
        List<String> seatNames,
        List<Integer> seatCardCounts,
        List<Boolean> seatIsBot,
        List<Integer> myHand,
        List<Integer> tableAttacks,
        List<Integer> tableDefenses,
        String statusMessage
) {
    public static void encode(CardStateS2CPacket m, FriendlyByteBuf buf) {
        buf.writeBlockPos(m.pos);
        buf.writeBoolean(m.openScreen);
        buf.writeVarInt(m.modeId);
        buf.writeBoolean(m.allowTanPassOn);
        buf.writeVarInt(m.betMode);
        buf.writeVarInt(m.phaseId);
        buf.writeVarInt(m.mySeat);
        buf.writeVarInt(m.activeSeat);
        buf.writeVarInt(m.defenderSeat);
        buf.writeVarInt(m.trumpCardId);
        buf.writeVarInt(m.deckLeft);
        buf.writeVarInt(m.baoMotSeat);

        buf.writeVarInt(m.seatNames.size());
        for (int i = 0; i < m.seatNames.size(); i++) {
            buf.writeUtf(m.seatNames.get(i), 64);
            buf.writeVarInt(m.seatCardCounts.get(i));
            buf.writeBoolean(m.seatIsBot.get(i));
        }

        buf.writeVarInt(m.myHand.size());
        for (int c : m.myHand) buf.writeVarInt(c);

        buf.writeVarInt(m.tableAttacks.size());
        for (int i = 0; i < m.tableAttacks.size(); i++) {
            buf.writeVarInt(m.tableAttacks.get(i));
            buf.writeVarInt(m.tableDefenses.get(i));
        }

        buf.writeUtf(m.statusMessage, 256);
    }

    public static CardStateS2CPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        boolean open = buf.readBoolean();
        int modeId = buf.readVarInt();
        boolean allowPass = buf.readBoolean();
        int bet = buf.readVarInt();
        int phase = buf.readVarInt();
        int mySeat = buf.readVarInt();
        int active = buf.readVarInt();
        int def = buf.readVarInt();
        int trump = buf.readVarInt();
        int deckLeft = buf.readVarInt();
        int baoMot = buf.readVarInt();

        int sCount = buf.readVarInt();
        List<String> names = new ArrayList<>(sCount);
        List<Integer> counts = new ArrayList<>(sCount);
        List<Boolean> bots = new ArrayList<>(sCount);
        for (int i = 0; i < sCount; i++) {
            names.add(buf.readUtf(64));
            counts.add(buf.readVarInt());
            bots.add(buf.readBoolean());
        }

        int hSize = buf.readVarInt();
        List<Integer> hand = new ArrayList<>(hSize);
        for (int i = 0; i < hSize; i++) hand.add(buf.readVarInt());

        int tSize = buf.readVarInt();
        List<Integer> atk = new ArrayList<>(tSize);
        List<Integer> defList = new ArrayList<>(tSize);
        for (int i = 0; i < tSize; i++) {
            atk.add(buf.readVarInt());
            defList.add(buf.readVarInt());
        }

        String status = buf.readUtf(256);
        return new CardStateS2CPacket(pos, open, modeId, allowPass, bet, phase, mySeat, active, def, trump, deckLeft, baoMot,
                names, counts, bots, hand, atk, defList, status);
    }

    public static void handle(CardStateS2CPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.handleCardState(msg)));
        ctx.setPacketHandled(true);
    }
}
