package com.tetviet.minigame.vongquay;

import com.tetviet.network.ModNetwork;
import com.tetviet.network.VongQuayStateS2CPacket;
import com.tetviet.registry.ModBlockEntities;
import com.tetviet.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.network.PacketDistributor;

import java.util.*;

/**
 * Vòng Quay Khai Xuân (8-slice Lucky Spring Prize Wheel):
 * Slices 0..7:
 *   0: ĐẠI CÁT (+5 Xu Tết)
 *   1: PHÁT TÀI (+3 Xu Tết)
 *   2: MAY MẮN (+2 Xu Tết)
 *   3: NGỌC XUÂN (+2 Ngọc Lục Bảo)
 *   4: KIM CƯƠNG (1 Kim Cương!)
 *   5: LỘC VÀNG (+2 Thỏi Vàng)
 *   6: THÊM LƯỢT (Hoàn 1 Xu + Quay tiếp!)
 *   7: CHÚC BÌNH AN (Hẹn lượt sau!)
 */
public class VongQuayBlockEntity extends BlockEntity {
    public static final String[] SLICE_LABELS = {
            "ĐẠI CÁT (+5 Xu)",
            "PHÁT TÀI (+3 Xu)",
            "MAY MẮN (+2 Xu)",
            "NGỌC XUÂN (+2 Ngọc)",
            "KIM CƯƠNG (+1 KC)",
            "LỘC VÀNG (+2 Vàng)",
            "THÊM LƯỢT (Hoàn Xu)",
            "CHÚC BÌNH AN"
    };

    private final Random random = new Random();
    private final Map<UUID, Integer> lastSlice = new HashMap<>();
    private final Map<UUID, Boolean> freeMode = new HashMap<>();

    public VongQuayBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.VONG_QUAY.get(), pos, state);
    }

    public void openFor(ServerPlayer player) {
        UUID id = player.getUUID();
        lastSlice.putIfAbsent(id, 0);
        freeMode.putIfAbsent(id, false);
        sync(player, true, false, "Bấm QUAY LỘC XUÂN (tốn 1 Xu Tết hoặc bật chế độ Quay Vui miễn phí)!");
    }

    public void handleAction(ServerPlayer player, int action) {
        UUID id = player.getUUID();
        freeMode.putIfAbsent(id, false);
        boolean isFree = freeMode.get(id);

        if (action == 1) {
            isFree = !isFree;
            freeMode.put(id, isFree);
            sync(player, false, false, isFree ? "Chế độ: QUAY VUI MIỄN PHÍ (không tốn Xu, thử vận may!)" : "Chế độ: QUAY NHẬN QUÀ (1 Xu Tết / lượt)");
            return;
        }

        if (action == 0) { // Spin!
            if (!isFree && !player.getAbilities().instabuild && !consumeXu(player)) {
                sync(player, false, false, "Bạn cần 1 Xu Tết để quay nhận quà (hoặc bấm Đổi chế độ sang Quay Vui)!");
                return;
            }

            // Weighted fair probabilities
            int r = random.nextInt(100);
            int slice;
            if (r < 12) slice = 0;       // Đại Cát +5 Xu
            else if (r < 28) slice = 1;  // Phát Tài +3 Xu
            else if (r < 48) slice = 2;  // May Mắn +2 Xu
            else if (r < 62) slice = 3;  // +2 Emerald
            else if (r < 67) slice = 4;  // +1 Diamond (5% jackpot!)
            else if (r < 79) slice = 5;  // +2 Gold
            else if (r < 90) slice = 6;  // Free retry
            else slice = 7;              // Good wishes

            lastSlice.put(id, slice);

            if (!isFree) {
                ItemStack prize = switch (slice) {
                    case 0 -> new ItemStack(ModItems.XU_TET.get(), 5);
                    case 1 -> new ItemStack(ModItems.XU_TET.get(), 3);
                    case 2 -> new ItemStack(ModItems.XU_TET.get(), 2);
                    case 3 -> new ItemStack(Items.EMERALD, 2);
                    case 4 -> new ItemStack(Items.DIAMOND, 1);
                    case 5 -> new ItemStack(Items.GOLD_INGOT, 2);
                    case 6 -> new ItemStack(ModItems.XU_TET.get(), 1);
                    default -> ItemStack.EMPTY;
                };
                if (!prize.isEmpty() && !player.getInventory().add(prize)) {
                    player.drop(prize, false);
                }
            }

            if (level != null) {
                level.playSound(null, worldPosition,
                        slice == 4 || slice == 0 ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.EXPERIENCE_ORB_PICKUP,
                        SoundSource.BLOCKS, 1.0F, 1.15F);
            }
            String msg = "Quay trúng: " + SLICE_LABELS[slice] + (isFree ? " (Chế độ Quay Vui)" : "!");
            sync(player, false, true, msg);
        }
    }

    private static boolean consumeXu(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (st.is(ModItems.XU_TET.get()) && st.getCount() > 0) {
                st.shrink(1);
                return true;
            }
        }
        return false;
    }

    private void sync(ServerPlayer player, boolean open, boolean animateSpin, String msg) {
        UUID id = player.getUUID();
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new VongQuayStateS2CPacket(
                worldPosition, open, animateSpin, freeMode.getOrDefault(id, false), lastSlice.getOrDefault(id, 0), msg
        ));
    }
}
