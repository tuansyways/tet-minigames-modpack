package com.tetviet.minigame.xiangqi;

import com.tetviet.network.ModNetwork;
import com.tetviet.network.XiangqiStateS2CPacket;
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

public class XiangqiBlockEntity extends BlockEntity {
    private final XiangqiEngine engine = new XiangqiEngine();
    private final Random random = new Random();
    private final Set<UUID> viewers = new HashSet<>();
    private UUID redId = null;
    private UUID blackId = null;
    private String redName = "Đỏ";
    private String blackName = "Bot Cờ Tướng AI";
    private boolean vsBot = true;
    private int botDelay = 0;

    public XiangqiBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.XIANGQI.get(), pos, state);
    }

    public void openFor(ServerPlayer player) {
        viewers.add(player.getUUID());
        if (redId == null) {
            redId = player.getUUID();
            redName = player.getName().getString();
            if (vsBot) blackName = "Bot Cờ Tướng AI";
            engine.reset(redName, blackName);
        } else if (!vsBot && !player.getUUID().equals(redId) && blackId == null) {
            blackId = player.getUUID();
            blackName = player.getName().getString();
            engine.reset(redName, blackName);
        }
        syncAll(true);
    }

    public void handleAction(ServerPlayer player, int action, int fr, int fc, int tr, int tc) {
        viewers.add(player.getUUID());
        int seat = player.getUUID().equals(redId) ? 0 : (player.getUUID().equals(blackId) ? 1 : -1);
        String[] names = {redName, blackName};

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
                redId = player.getUUID();
                redName = player.getName().getString();
                if (vsBot) { blackId = null; blackName = "Bot Cờ Tướng AI"; }
                engine.reset(redName, blackName);
                botDelay = 0;
                syncAll(false);
            }
            case 2 -> { // Toggle vsBot <-> PvP
                vsBot = !vsBot;
                redId = player.getUUID();
                redName = player.getName().getString();
                blackId = null;
                blackName = vsBot ? "Bot Cờ Tướng AI" : "Chờ người chơi 2...";
                engine.reset(redName, blackName);
                botDelay = 0;
                syncAll(false);
            }
            case 3 -> viewers.remove(player.getUUID());
        }
    }

    private void playMoveSound() {
        if (level == null) return;
        if (engine.inCheck) level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.get(), SoundSource.BLOCKS, 1.0F, 1.1F);
        else if (engine.lastCapturedPiece != 0) level.playSound(null, worldPosition, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.9F, 1.15F);
        else level.playSound(null, worldPosition, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.85F, 1.05F);
    }

    private void rewardWinner() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        level.playSound(null, worldPosition, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 1.0F, 1.1F);
        UUID winId = engine.winner == 0 ? redId : (engine.winner == 1 ? blackId : null);
        if (winId != null) {
            ServerPlayer sp = serverLevel.getServer().getPlayerList().getPlayer(winId);
            if (sp != null) {
                ItemStack prize = new ItemStack(ModItems.XU_TET.get(), 5);
                if (!sp.getInventory().add(prize)) sp.drop(prize, false);
            }
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, XiangqiBlockEntity be) {
        if (!be.vsBot || be.engine.finished || be.engine.currentTurn != 1) return;
        if (be.botDelay > 0) { be.botDelay--; return; }
        String[] names = {be.redName, be.blackName};
        if (be.engine.performBotMove(names, be.random)) {
            be.playMoveSound();
            if (be.engine.finished) be.rewardWinner();
            be.syncAll(false);
        }
    }

    private void syncAll(boolean openScreen) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        int[] flat = new int[90];
        for (int r = 0; r < 10; r++) for (int c = 0; c < 9; c++) flat[r * 9 + c] = engine.board[r][c];

        Iterator<UUID> it = viewers.iterator();
        while (it.hasNext()) {
            UUID uid = it.next();
            ServerPlayer sp = serverLevel.getServer().getPlayerList().getPlayer(uid);
            if (sp == null || sp.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) > 256.0D) {
                it.remove();
                continue;
            }
            int mySeat = uid.equals(redId) ? 0 : (uid.equals(blackId) ? 1 : -1);
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new XiangqiStateS2CPacket(
                    worldPosition, openScreen, vsBot, mySeat, engine.currentTurn, engine.inCheck, engine.finished, engine.winner,
                    engine.lastFromR, engine.lastFromC, engine.lastToR, engine.lastToC,
                    engine.lastMovedPiece, engine.lastCapturedPiece,
                    flat, redName, blackName, engine.statusMessage
            ));
        }
    }
}
