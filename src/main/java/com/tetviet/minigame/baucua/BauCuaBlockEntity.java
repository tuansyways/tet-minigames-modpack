package com.tetviet.minigame.baucua;

import com.tetviet.network.BauCuaStateS2CPacket;
import com.tetviet.network.ModNetwork;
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
 * Vietnamese Bầu Cua Tôm Cá table:
 * Mascots: 0=Bầu, 1=Cua, 2=Tôm, 3=Cá, 4=Gà, 5=Nai
 * Currency modes: 0=Điểm Vui (free points), 1=Hạt Dưa, 2=Ngọc Lục Bảo
 */
public class BauCuaBlockEntity extends BlockEntity {
    public static final String[] MASCOT_NAMES = {"Bầu", "Cua", "Tôm", "Cá", "Gà", "Nai"};

    private final Map<UUID, Integer> funPoints = new HashMap<>();
    private final Map<UUID, int[]> bets = new HashMap<>();
    private final Map<UUID, Integer> currencyModes = new HashMap<>();
    private final Random random = new Random();
    private int[] lastDice = {0, 1, 2};

    public BauCuaBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BAU_CUA.get(), pos, state);
    }

    public void openFor(ServerPlayer player) {
        funPoints.putIfAbsent(player.getUUID(), 100);
        bets.putIfAbsent(player.getUUID(), new int[6]);
        currencyModes.putIfAbsent(player.getUUID(), 0);
        syncPlayer(player, true, "Chọn ô linh vật để đặt cược rồi bấm Lắc Bát!");
    }

    public void handleAction(ServerPlayer player, int action, int mascotIndex) {
        UUID id = player.getUUID();
        funPoints.putIfAbsent(id, 100);
        bets.putIfAbsent(id, new int[6]);
        currencyModes.putIfAbsent(id, 0);

        int[] playerBets = bets.get(id);
        int curr = currencyModes.get(id);

        switch (action) {
            case 0 -> { // Add bet on mascotIndex
                if (mascotIndex < 0 || mascotIndex >= 6) return;
                int unit = curr == 0 ? 10 : 1;
                if (curr == 0) {
                    int pts = funPoints.get(id);
                    if (pts < unit) {
                        syncPlayer(player, false, "Hết điểm vui! Bấm 'Nạp lại 100 điểm' để chơi tiếp.");
                        return;
                    }
                    funPoints.put(id, pts - unit);
                    playerBets[mascotIndex] += unit;
                } else {
                    Item item = curr == 1 ? ModItems.XU_TET.get() : Items.EMERALD;
                    if (!player.getAbilities().instabuild && !takeOne(player, item)) {
                        syncPlayer(player, false, "Bạn không đủ " + (curr == 1 ? "Xu Tết" : "Ngọc Lục Bảo") + "!");
                        return;
                    }
                    playerBets[mascotIndex] += 1;
                }
                if (level != null) level.playSound(null, worldPosition, SoundEvents.UI_BUTTON_CLICK.get(), SoundSource.BLOCKS, 0.7F, 1.2F);
                syncPlayer(player, false, "Đã đặt vào ô " + MASCOT_NAMES[mascotIndex] + "!");
            }
            case 1 -> { // Clear & refund bets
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
            case 3 -> { // Refill fun points
                if (funPoints.get(id) < 100) funPoints.put(id, 100);
                syncPlayer(player, false, "Đã nạp đủ 100 Điểm Vui! Chúc may mắn!");
            }
            case 4 -> { // Roll the 3 dice!
                int totalBet = 0;
                for (int b : playerBets) totalBet += b;
                if (totalBet == 0) {
                    syncPlayer(player, false, "Hãy đặt ít nhất 1 ô trước khi Lắc Bát!");
                    return;
                }
                lastDice = new int[]{random.nextInt(6), random.nextInt(6), random.nextInt(6)};
                int[] counts = new int[6];
                for (int d : lastDice) counts[d]++;

                int totalReturn = 0;
                for (int i = 0; i < 6; i++) {
                    if (playerBets[i] > 0 && counts[i] > 0) {
                        totalReturn += playerBets[i] * (1 + counts[i]);
                    }
                    playerBets[i] = 0;
                }

                if (totalReturn > 0) {
                    if (curr == 0) {
                        funPoints.put(id, funPoints.get(id) + totalReturn);
                    } else {
                        Item item = curr == 1 ? ModItems.XU_TET.get() : Items.EMERALD;
                        ItemStack win = new ItemStack(item, totalReturn);
                        if (!player.getInventory().add(win)) player.drop(win, false);
                    }
                    if (level != null) level.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.9F, 1.25F);
                } else {
                    if (level != null) level.playSound(null, worldPosition, SoundEvents.WOODEN_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 1.0F, 0.8F);
                }

                String resStr = MASCOT_NAMES[lastDice[0]] + " - " + MASCOT_NAMES[lastDice[1]] + " - " + MASCOT_NAMES[lastDice[2]];
                String msg = totalReturn > 0
                        ? "Mở bát: " + resStr + " -> Trúng thưởng +" + totalReturn + "!"
                        : "Mở bát: " + resStr + " -> Chúc may mắn ván sau!";
                syncPlayer(player, false, msg);
            }
        }
    }

    private void refundBets(ServerPlayer player, int[] playerBets, int curr) {
        int sum = 0;
        for (int i = 0; i < 6; i++) {
            sum += playerBets[i];
            playerBets[i] = 0;
        }
        if (sum <= 0) return;
        if (curr == 0) {
            funPoints.put(player.getUUID(), funPoints.get(player.getUUID()) + sum);
        } else {
            Item item = curr == 1 ? ModItems.XU_TET.get() : Items.EMERALD;
            ItemStack refund = new ItemStack(item, sum);
            if (!player.getInventory().add(refund)) player.drop(refund, false);
        }
    }

    private static boolean takeOne(ServerPlayer player, Item item) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (st.is(item) && st.getCount() > 0) {
                st.shrink(1);
                return true;
            }
        }
        return false;
    }

    private void syncPlayer(ServerPlayer player, boolean openScreen, String msg) {
        UUID id = player.getUUID();
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new BauCuaStateS2CPacket(
                worldPosition, openScreen, currencyModes.getOrDefault(id, 0),
                funPoints.getOrDefault(id, 100), bets.getOrDefault(id, new int[6]), lastDice, msg
        ));
    }
}
