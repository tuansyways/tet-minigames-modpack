package com.tetviet.minigame.xocdia;

import com.tetviet.network.ModNetwork;
import com.tetviet.network.XocDiaStateS2CPacket;
import com.tetviet.registry.ModBlockEntities;
import com.tetviet.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.network.PacketDistributor;

import java.util.*;

/**
 * Vietnamese Xóc Đĩa Bát Tràng (4 two-sided Red/White discs):
 * Betting doors (0..5):
 *   0 = Chẵn (0, 2, or 4 Red)  -> x2
 *   1 = Lẻ (1 or 3 Red)        -> x2
 *   2 = 4 Đỏ (Tứ Tử Đỏ)        -> x10
 *   3 = 4 Trắng (Tứ Tử Trắng)  -> x10
 *   4 = 3 Đỏ 1 Trắng           -> x4
 *   5 = 3 Trắng 1 Đỏ           -> x4
 */
public class XocDiaBlockEntity extends BlockEntity {
    public static final String[] DOOR_NAMES = {"Chẵn (x2)", "Lẻ (x2)", "4 Đỏ (x10)", "4 Trắng (x10)", "3 Đỏ 1 Trắng (x4)", "3 Trắng 1 Đỏ (x4)"};

    private final Map<UUID, Integer> funPoints = new HashMap<>();
    private final Map<UUID, int[]> bets = new HashMap<>();
    private final Map<UUID, Integer> currencyModes = new HashMap<>();
    private final Random random = new Random();
    private int[] lastDiscs = {1, 0, 1, 0}; // 1 = Red, 0 = White

    public XocDiaBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.XOC_DIA.get(), pos, state);
    }

    public void openFor(ServerPlayer player) {
        UUID id = player.getUUID();
        funPoints.putIfAbsent(id, 100);
        bets.putIfAbsent(id, new int[6]);
        currencyModes.putIfAbsent(id, 0);
        syncPlayer(player, true, "Đặt cửa Chẵn/Lẻ hoặc Tứ Tử rồi bấm Xóc Đĩa!");
    }

    public void handleAction(ServerPlayer player, int action, int door) {
        UUID id = player.getUUID();
        funPoints.putIfAbsent(id, 100);
        bets.putIfAbsent(id, new int[6]);
        currencyModes.putIfAbsent(id, 0);

        int[] playerBets = bets.get(id);
        int curr = currencyModes.get(id);

        switch (action) {
            case 0 -> { // Bet on door 0..5
                if (door < 0 || door >= 6) return;
                int unit = curr == 0 ? 10 : 1;
                if (curr == 0) {
                    int pts = funPoints.get(id);
                    if (pts < unit) {
                        syncPlayer(player, false, "Hết điểm vui! Bấm 'Nạp 100đ' để chơi tiếp.");
                        return;
                    }
                    funPoints.put(id, pts - unit);
                    playerBets[door] += unit;
                } else {
                    Item item = curr == 1 ? ModItems.XU_TET.get() : Items.EMERALD;
                    if (!player.getAbilities().instabuild && !takeOne(player, item)) {
                        syncPlayer(player, false, "Bạn không đủ " + (curr == 1 ? "Xu Tết" : "Ngọc Lục Bảo") + "!");
                        return;
                    }
                    playerBets[door] += 1;
                }
                if (level != null) level.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.get(), SoundSource.BLOCKS, 0.7F, 1.25F);
                syncPlayer(player, false, "Đã đặt cửa " + DOOR_NAMES[door] + "!");
            }
            case 1 -> { // Clear bets
                refundBets(player, playerBets, curr);
                syncPlayer(player, false, "Đã hoàn trả toàn bộ cược.");
            }
            case 2 -> { // Switch currency
                refundBets(player, playerBets, curr);
                curr = (curr + 1) % 3;
                currencyModes.put(id, curr);
                String modeName = curr == 0 ? "Điểm Vui" : (curr == 1 ? "Xu Tết" : "Ngọc Lục Bảo");
                syncPlayer(player, false, "Đổi kiểu cược: " + modeName);
            }
            case 3 -> { // Refill points
                if (funPoints.get(id) < 100) funPoints.put(id, 100);
                syncPlayer(player, false, "Đã nạp đủ 100 Điểm Vui!");
            }
            case 4 -> { // Shake & Reveal!
                int total = 0;
                for (int b : playerBets) total += b;
                if (total == 0) {
                    syncPlayer(player, false, "Hãy đặt ít nhất 1 cửa trước khi Xóc Đĩa!");
                    return;
                }

                int redCount = 0;
                for (int i = 0; i < 4; i++) {
                    lastDiscs[i] = random.nextBoolean() ? 1 : 0;
                    redCount += lastDiscs[i];
                }
                int whiteCount = 4 - redCount;
                boolean isEven = (redCount % 2 == 0);

                int payout = 0;
                if (isEven) payout += playerBets[0] * 2;
                else payout += playerBets[1] * 2;
                if (redCount == 4) payout += playerBets[2] * 10;
                if (whiteCount == 4) payout += playerBets[3] * 10;
                if (redCount == 3) payout += playerBets[4] * 4;
                if (whiteCount == 3) payout += playerBets[5] * 4;
                Arrays.fill(playerBets, 0);

                if (payout > 0) {
                    if (curr == 0) funPoints.put(id, funPoints.get(id) + payout);
                    else {
                        Item item = curr == 1 ? ModItems.XU_TET.get() : Items.EMERALD;
                        ItemStack win = new ItemStack(item, payout);
                        if (!player.getInventory().add(win)) player.drop(win, false);
                    }
                    if (level != null) level.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.9F, 1.3F);
                } else {
                    if (level != null) level.playSound(null, worldPosition, SoundEvents.DECORATED_POT_STEP, SoundSource.BLOCKS, 1.0F, 0.9F);
                }

                String res = redCount + " Đỏ - " + whiteCount + " Trắng (" + (isEven ? "CHẴN" : "LẺ") + ")";
                String msg = payout > 0 ? "Mở bát: " + res + " -> TRÚNG +" + payout + "!" : "Mở bát: " + res + " -> Hẹn ván sau!";
                syncPlayer(player, false, msg);
            }
        }
    }

    private void refundBets(ServerPlayer player, int[] playerBets, int curr) {
        int sum = 0;
        for (int i = 0; i < 6; i++) { sum += playerBets[i]; playerBets[i] = 0; }
        if (sum <= 0) return;
        if (curr == 0) funPoints.put(player.getUUID(), funPoints.get(player.getUUID()) + sum);
        else {
            Item item = curr == 1 ? ModItems.XU_TET.get() : Items.EMERALD;
            ItemStack refund = new ItemStack(item, sum);
            if (!player.getInventory().add(refund)) player.drop(refund, false);
        }
    }

    private static boolean takeOne(ServerPlayer player, Item item) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (st.is(item) && st.getCount() > 0) { st.shrink(1); return true; }
        }
        return false;
    }

    private void syncPlayer(ServerPlayer player, boolean open, String msg) {
        UUID id = player.getUUID();
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new XocDiaStateS2CPacket(
                worldPosition, open, currencyModes.getOrDefault(id, 0),
                funPoints.getOrDefault(id, 100), bets.getOrDefault(id, new int[6]), lastDiscs, msg
        ));
    }
}
