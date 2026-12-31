package com.tetviet.minigame.oanquan;

import com.tetviet.network.ModNetwork;
import com.tetviet.network.OAnQuanStateS2CPacket;
import com.tetviet.registry.ModBlockEntities;
import com.tetviet.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.network.PacketDistributor;

import java.util.*;

public class OAnQuanBlockEntity extends BlockEntity {
    private final OAnQuanEngine engine = new OAnQuanEngine();
    private final Random random = new Random();
    private final Set<UUID> viewers = new HashSet<>();
    private UUID player0 = null;
    private UUID player1 = null; // null = Bot Dân Làng!
    private String name0 = "Người chơi 1";
    private String name1 = "Bot Dân Làng";
    private boolean vsBot = true;
    private int botDelay = 0;

    public OAnQuanBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.O_AN_QUAN.get(), pos, state);
    }

    public void openFor(ServerPlayer player) {
        viewers.add(player.getUUID());
        if (player0 == null) {
            player0 = player.getUUID();
            name0 = player.getName().getString();
            if (vsBot) name1 = "Bot Dân Làng";
            engine.reset(name0, name1);
        } else if (!vsBot && !player.getUUID().equals(player0) && player1 == null) {
            player1 = player.getUUID();
            name1 = player.getName().getString();
            engine.reset(name0, name1);
        }
        syncAll(true);
    }

    public void handleAction(ServerPlayer player, int action, int cell, int dir) {
        viewers.add(player.getUUID());
        int seat = player.getUUID().equals(player0) ? 0 : (player.getUUID().equals(player1) ? 1 : -1);
        String[] names = {name0, name1};

        switch (action) {
            case 0 -> { // Make move
                if (seat < 0) return;
                if (engine.makeMove(seat, cell, dir, names)) {
                    if (level != null) {
                        level.playSound(null, worldPosition,
                                engine.lastEatenPoints > 0 ? SoundEvents.EXPERIENCE_ORB_PICKUP : SoundEvents.STONE_PLACE,
                                SoundSource.BLOCKS, 0.85F, 1.15F);
                    }
                    if (engine.finished) rewardWinner();
                    else if (vsBot && engine.currentTurn == 1) botDelay = 24;
                }
                syncAll(false);
            }
            case 1 -> { // Reset / New Game
                player0 = player.getUUID();
                name0 = player.getName().getString();
                if (vsBot) {
                    player1 = null;
                    name1 = "Bot Dân Làng";
                }
                engine.reset(name0, name1);
                botDelay = 0;
                syncAll(false);
            }
            case 2 -> { // Toggle vs Bot <-> PvP (2 Players)
                vsBot = !vsBot;
                player0 = player.getUUID();
                name0 = player.getName().getString();
                player1 = null;
                name1 = vsBot ? "Bot Dân Làng" : "Chờ người chơi 2...";
                engine.reset(name0, name1);
                botDelay = 0;
                syncAll(false);
            }
            case 3 -> { // Close viewer
                viewers.remove(player.getUUID());
            }
        }
    }

    private void rewardWinner() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        level.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.9F, 1.2F);
        UUID winId = engine.winner == 0 ? player0 : (engine.winner == 1 ? player1 : null);
        if (winId != null) {
            ServerPlayer sp = serverLevel.getServer().getPlayerList().getPlayer(winId);
            if (sp != null) {
                ItemStack prize = new ItemStack(ModItems.XU_TET.get(), 3);
                if (!sp.getInventory().add(prize)) sp.drop(prize, false);
            }
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, OAnQuanBlockEntity be) {
        if (!be.vsBot || be.engine.finished || be.engine.currentTurn != 1) return;
        if (be.botDelay > 0) {
            be.botDelay--;
            return;
        }
        String[] names = {be.name0, be.name1};
        if (be.engine.performBotMove(names, be.random)) {
            level.playSound(null, pos,
                    be.engine.lastEatenPoints > 0 ? SoundEvents.EXPERIENCE_ORB_PICKUP : SoundEvents.STONE_PLACE,
                    SoundSource.BLOCKS, 0.8F, 0.95F);
            if (be.engine.finished) be.rewardWinner();
            be.syncAll(false);
        }
    }

    private void syncAll(boolean openScreen) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        Iterator<UUID> it = viewers.iterator();
        while (it.hasNext()) {
            UUID uid = it.next();
            ServerPlayer sp = serverLevel.getServer().getPlayerList().getPlayer(uid);
            if (sp == null || sp.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) > 256.0D) {
                it.remove();
                continue;
            }
            int mySeat = uid.equals(player0) ? 0 : (uid.equals(player1) ? 1 : -1);
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new OAnQuanStateS2CPacket(
                    worldPosition, openScreen, vsBot, mySeat, engine.currentTurn, engine.finished,
                    engine.dan, engine.hasQuan, engine.score, engine.lastHighlightCell,
                    engine.lastEatenPoints, new ArrayList<>(engine.lastTrail),
                    name0, name1, engine.statusMessage
            ));
        }
    }
}
