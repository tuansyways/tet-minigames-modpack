package com.tetviet.minigame.chess;

import com.tetviet.network.ChessStateS2CPacket;
import com.tetviet.network.ModNetwork;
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

public class ChessBlockEntity extends BlockEntity {
    private final ChessEngine engine = new ChessEngine();
    private final Random random = new Random();
    private final Set<UUID> viewers = new HashSet<>();
    private UUID whiteId = null;
    private UUID blackId = null;
    private String whiteName = "Trắng";
    private String blackName = "Bot Cờ Vua AI";
    private boolean vsBot = true;
    private int botDelay = 0;

    public ChessBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CHESS.get(), pos, state);
    }

    public void openFor(ServerPlayer player) {
        viewers.add(player.getUUID());
        if (whiteId == null) {
            whiteId = player.getUUID();
            whiteName = player.getName().getString();
            if (vsBot) blackName = "Bot Cờ Vua AI";
            engine.reset(whiteName, blackName);
        } else if (!vsBot && !player.getUUID().equals(whiteId) && blackId == null) {
            blackId = player.getUUID();
            blackName = player.getName().getString();
            engine.reset(whiteName, blackName);
        }
        syncAll(true);
    }

    public void handleAction(ServerPlayer player, int action, int fr, int fc, int tr, int tc) {
        viewers.add(player.getUUID());
        int seat = player.getUUID().equals(whiteId) ? 0 : (player.getUUID().equals(blackId) ? 1 : -1);
        String[] names = {whiteName, blackName};

        switch (action) {
            case 0 -> { // Make move
                if (seat < 0) return;
                if (engine.makeMove(seat, fr, fc, tr, tc, names)) {
                    playMoveSound();
                    if (engine.finished) rewardWinner();
                    else if (vsBot && engine.currentTurn == 1) botDelay = 18;
                }
                syncAll(false);
            }
            case 1 -> { // New Game
                whiteId = player.getUUID();
                whiteName = player.getName().getString();
                if (vsBot) { blackId = null; blackName = "Bot Cờ Vua AI"; }
                engine.reset(whiteName, blackName);
                botDelay = 0;
                syncAll(false);
            }
            case 2 -> { // Toggle vsBot <-> PvP
                vsBot = !vsBot;
                whiteId = player.getUUID();
                whiteName = player.getName().getString();
                blackId = null;
                blackName = vsBot ? "Bot Cờ Vua AI" : "Chờ người chơi 2...";
                engine.reset(whiteName, blackName);
                botDelay = 0;
                syncAll(false);
            }
            case 3 -> viewers.remove(player.getUUID());
        }
    }

    private void playMoveSound() {
        if (level == null) return;
        if (engine.inCheck) level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.get(), SoundSource.BLOCKS, 1.0F, 1.15F);
        else if (engine.lastCapturedPiece != 0) level.playSound(null, worldPosition, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.85F, 1.2F);
        else level.playSound(null, worldPosition, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.8F, 1.15F);
    }

    private void rewardWinner() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        level.playSound(null, worldPosition, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 1.0F, 1.1F);
        UUID winId = engine.winner == 0 ? whiteId : (engine.winner == 1 ? blackId : null);
        if (winId != null) {
            ServerPlayer sp = serverLevel.getServer().getPlayerList().getPlayer(winId);
            if (sp != null) {
                ItemStack prize = new ItemStack(ModItems.XU_TET.get(), 5);
                if (!sp.getInventory().add(prize)) sp.drop(prize, false);
            }
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ChessBlockEntity be) {
        if (!be.vsBot || be.engine.finished || be.engine.currentTurn != 1) return;
        if (be.botDelay > 0) { be.botDelay--; return; }
        String[] names = {be.whiteName, be.blackName};
        if (be.engine.performBotMove(names, be.random)) {
            be.playMoveSound();
            if (be.engine.finished) be.rewardWinner();
            be.syncAll(false);
        }
    }

    private void syncAll(boolean openScreen) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        int[] flat = new int[64];
        for (int r = 0; r < 8; r++) for (int c = 0; c < 8; c++) flat[r * 8 + c] = engine.board[r][c];
        int castleMask = (engine.castleRights[0] ? 1 : 0) | (engine.castleRights[1] ? 2 : 0)
                | (engine.castleRights[2] ? 4 : 0) | (engine.castleRights[3] ? 8 : 0);

        Iterator<UUID> it = viewers.iterator();
        while (it.hasNext()) {
            UUID uid = it.next();
            ServerPlayer sp = serverLevel.getServer().getPlayerList().getPlayer(uid);
            if (sp == null || sp.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) > 256.0D) {
                it.remove();
                continue;
            }
            int mySeat = uid.equals(whiteId) ? 0 : (uid.equals(blackId) ? 1 : -1);
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new ChessStateS2CPacket(
                    worldPosition, openScreen, vsBot, mySeat, engine.currentTurn, engine.inCheck, engine.finished, engine.winner,
                    castleMask, engine.epRow, engine.epCol,
                    engine.lastFromR, engine.lastFromC, engine.lastToR, engine.lastToC,
                    engine.lastMovedPiece, engine.lastCapturedPiece, engine.lastWasPromotion,
                    flat, whiteName, blackName, engine.statusMessage
            ));
        }
    }
}
