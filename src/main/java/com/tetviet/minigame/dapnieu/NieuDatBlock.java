package com.tetviet.minigame.dapnieu;

import com.tetviet.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Hanging Clay Pot for the traditional Vietnamese "Đập Niêu Đất" (Blindfolded Clay Pot Smashing) festival game!
 * Smash it with a Gậy Đập Niêu (left-click OR right-click with Gậy Đập Niêu!) to shatter it for festive surprises!
 */
public class NieuDatBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(3, 1, 3, 13, 15, 13);

    public NieuDatBlock(Properties properties) {
        super(properties);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (held.is(ModItems.GAY_DAP_NIEU.get())) {
            if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
                smashPot(serverLevel, pos, player);
                level.removeBlock(pos, false);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            player.displayClientMessage(Component.translatable("message.tetviet.nieu_hint").withStyle(ChatFormatting.YELLOW), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && level instanceof ServerLevel serverLevel && !player.getAbilities().instabuild) {
            if (player.getMainHandItem().is(ModItems.GAY_DAP_NIEU.get())) {
                smashPot(serverLevel, pos, player);
            } else {
                // Normal pick-up if broken without the hitting stick
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(ModItems.NIEU_DAT_TET.get()));
            }
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    private void smashPot(ServerLevel level, BlockPos pos, Player player) {
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.5;
        double cz = pos.getZ() + 0.5;

        level.playSound(null, pos, SoundEvents.DECORATED_POT_SHATTER, SoundSource.BLOCKS, 1.4F, 1.0F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.TERRACOTTA.defaultBlockState()),
                cx, cy, cz, 32, 0.35, 0.35, 0.35, 0.18);
        level.sendParticles(ParticleTypes.FIREWORK, cx, cy + 0.25, cz, 22, 0.35, 0.35, 0.35, 0.16);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, cx, cy + 0.3, cz, 12, 0.45, 0.35, 0.45, 0.05);

        boolean blindBonus = GayDapNieuItem.hasBlindfoldBonus(player);
        int mult = blindBonus ? 2 : 1;
        if (blindBonus) {
            player.getPersistentData().remove(GayDapNieuItem.TAG_BLINDFOLD_UNTIL);
            level.playSound(null, pos, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 1.2F);
            level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, cx, cy + 0.4, cz, 36, 0.4, 0.4, 0.4, 0.25);
        }

        RandomSource rand = level.getRandom();
        int roll = rand.nextInt(100);
        String prefix = blindBonus ? "[BỊT MẮT x2!] " : "";

        if (roll < 36) {
            int qty = (3 + rand.nextInt(6)) * mult;
            Containers.dropItemStack(level, cx, cy, cz, new ItemStack(ModItems.XU_TET.get(), qty));
            player.displayClientMessage(Component.literal(prefix).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    .append(Component.translatable("message.tetviet.nieu_xu", qty).withStyle(ChatFormatting.YELLOW)), false);
        } else if (roll < 58) {
            int qty = (1 + rand.nextInt(3)) * mult;
            Containers.dropItemStack(level, cx, cy, cz, new ItemStack(Items.EMERALD, qty));
            player.displayClientMessage(Component.literal(prefix).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    .append(Component.translatable("message.tetviet.nieu_emerald", qty).withStyle(ChatFormatting.GREEN)), false);
        } else if (roll < 72) {
            int qty = (2 + rand.nextInt(3)) * mult;
            Containers.dropItemStack(level, cx, cy, cz, new ItemStack(Items.GOLD_INGOT, qty));
            player.displayClientMessage(Component.literal(prefix).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    .append(Component.translatable("message.tetviet.nieu_gold", qty).withStyle(ChatFormatting.GOLD)), false);
        } else if (roll < 80) {
            int qty = 1 * mult;
            Containers.dropItemStack(level, cx, cy, cz, new ItemStack(Items.DIAMOND, qty));
            level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.2F);
            player.displayClientMessage(Component.literal(prefix).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    .append(Component.translatable("message.tetviet.nieu_jackpot", qty).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)), false);
        } else if (roll < 92) {
            // Hilarious festival prank: a Chicken or Rabbit jumps out + consolation Xu Tết!
            if (rand.nextBoolean()) {
                Chicken chicken = EntityType.CHICKEN.create(level);
                if (chicken != null) {
                    chicken.setPos(cx, cy, cz);
                    chicken.setDeltaMovement((rand.nextDouble() - 0.5) * 0.4, 0.35, (rand.nextDouble() - 0.5) * 0.4);
                    level.addFreshEntity(chicken);
                }
            } else {
                Rabbit rabbit = EntityType.RABBIT.create(level);
                if (rabbit != null) {
                    rabbit.setPos(cx, cy, cz);
                    rabbit.setDeltaMovement((rand.nextDouble() - 0.5) * 0.4, 0.4, (rand.nextDouble() - 0.5) * 0.4);
                    level.addFreshEntity(rabbit);
                }
            }
            Containers.dropItemStack(level, cx, cy, cz, new ItemStack(ModItems.XU_TET.get(), 2 * mult));
            player.displayClientMessage(Component.translatable("message.tetviet.nieu_pet").withStyle(ChatFormatting.LIGHT_PURPLE), false);
        } else {
            // Empty funny pot!
            player.displayClientMessage(Component.translatable("message.tetviet.nieu_empty").withStyle(ChatFormatting.GRAY), false);
        }
    }
}
