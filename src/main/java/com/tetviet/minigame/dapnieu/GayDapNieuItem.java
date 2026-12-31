package com.tetviet.minigame.dapnieu;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Gậy Đập Niêu:
 * - Left-click / break a Niêu Đất Tết to smash it open for festive rewards!
 * - Right-click in the air to activate "Bịt Mắt Đập Niêu" (Blindfold Challenge):
 *   applies brief Blindness (5s) + spins you around, and doubles rewards (x2) if you smash a Niêu within 10 seconds!
 */
public class GayDapNieuItem extends Item {
    public static final String TAG_BLINDFOLD_UNTIL = "tetviet_blindfold_until";

    public GayDapNieuItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            long until = level.getGameTime() + 20 * 10; // 10s bonus window
            player.getPersistentData().putLong(TAG_BLINDFOLD_UNTIL, until);
            player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 20 * 5, 0, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 5, 0, false, false));
            level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.get(), SoundSource.PLAYERS, 1.0F, 1.3F);
            // 360-degree golden swirl ring around the player!
            for (int i = 0; i < 24; i++) {
                double a = (Math.PI * 2.0 * i) / 24.0;
                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                        player.getX() + Math.cos(a) * 1.1, player.getY() + 1.0, player.getZ() + Math.sin(a) * 1.1,
                        1, 0, 0.08, 0, 0.04);
            }
            player.displayClientMessage(Component.translatable("message.tetviet.blindfold_start").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
            player.getCooldowns().addCooldown(this, 60);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    public static boolean hasBlindfoldBonus(Player player) {
        long until = player.getPersistentData().getLong(TAG_BLINDFOLD_UNTIL);
        return player.level().getGameTime() <= until;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.tetviet.gay_dap_nieu_1").withStyle(ChatFormatting.YELLOW));
        tooltip.add(Component.translatable("tooltip.tetviet.gay_dap_nieu_2").withStyle(ChatFormatting.GOLD));
    }
}
