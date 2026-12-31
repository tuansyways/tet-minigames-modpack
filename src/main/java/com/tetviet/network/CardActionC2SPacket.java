package com.tetviet.network;

import com.tetviet.minigame.card.CardTableBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public record CardActionC2SPacket(BlockPos pos, int actionType, List<Integer> cardIds) {
    public static void encode(CardActionC2SPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeVarInt(msg.actionType);
        buf.writeVarInt(msg.cardIds.size());
        for (int id : msg.cardIds) buf.writeVarInt(id);
    }

    public static CardActionC2SPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        int action = buf.readVarInt();
        int size = buf.readVarInt();
        List<Integer> cards = new ArrayList<>(size);
        for (int i = 0; i < size; i++) cards.add(buf.readVarInt());
        return new CardActionC2SPacket(pos, action, cards);
    }

    public static void handle(CardActionC2SPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sp = ctx.getSender();
            if (sp != null && sp.level().isLoaded(msg.pos)) {
                if (sp.level().getBlockEntity(msg.pos) instanceof CardTableBlockEntity be) {
                    be.handleAction(sp, msg.actionType, msg.cardIds);
                }
            }
        });
        ctx.setPacketHandled(true);
    }
}
