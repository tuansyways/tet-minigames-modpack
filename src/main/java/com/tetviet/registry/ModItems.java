package com.tetviet.registry;

import com.tetviet.TetVietMod;
import com.tetviet.minigame.dapnieu.GayDapNieuItem;
import com.tetviet.minigame.item.XuTetItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, TetVietMod.MOD_ID);

    private static RegistryObject<Item> blockItem(String name, RegistryObject<Block> block, String tooltipKey) {
        return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()) {
            @Override
            public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
                if (tooltipKey != null) tooltip.add(Component.translatable(tooltipKey).withStyle(ChatFormatting.YELLOW));
            }
        });
    }

    // Mini-game Tables & Props
    public static final RegistryObject<Item> CHIEU_COI_TET = blockItem("chieu_coi_tet", ModBlocks.CHIEU_COI_TET, "tooltip.tetviet.chieu_coi");
    public static final RegistryObject<Item> BAN_BAU_CUA = blockItem("ban_bau_cua", ModBlocks.BAN_BAU_CUA, "tooltip.tetviet.ban_bau_cua");
    public static final RegistryObject<Item> BAN_O_AN_QUAN = blockItem("ban_o_an_quan", ModBlocks.BAN_O_AN_QUAN, "tooltip.tetviet.ban_o_an_quan");
    public static final RegistryObject<Item> BAN_XOC_DIA = blockItem("ban_xoc_dia", ModBlocks.BAN_XOC_DIA, "tooltip.tetviet.ban_xoc_dia");
    public static final RegistryObject<Item> BAN_VONG_QUAY = blockItem("ban_vong_quay", ModBlocks.BAN_VONG_QUAY, "tooltip.tetviet.ban_vong_quay");
    public static final RegistryObject<Item> NIEU_DAT_TET = blockItem("nieu_dat_tet", ModBlocks.NIEU_DAT_TET, "tooltip.tetviet.nieu_dat");
    public static final RegistryObject<Item> BAN_CO_VUA = blockItem("ban_co_vua", ModBlocks.BAN_CO_VUA, "tooltip.tetviet.ban_co_vua");
    public static final RegistryObject<Item> BAN_CO_TUONG = blockItem("ban_co_tuong", ModBlocks.BAN_CO_TUONG, "tooltip.tetviet.ban_co_tuong");
    public static final RegistryObject<Item> BAN_UNO = blockItem("ban_uno", ModBlocks.BAN_UNO, "tooltip.tetviet.ban_uno");

    // Mini-game Items
    public static final RegistryObject<Item> XU_TET = ITEMS.register("xu_tet",
            () -> new XuTetItem(new Item.Properties()));

    public static final RegistryObject<Item> BO_BAI_TU_LO_KHO = ITEMS.register("bo_bai_tu_lo_kho",
            () -> new Item(new Item.Properties().stacksTo(16)) {
                @Override
                public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
                    tooltip.add(Component.translatable("tooltip.tetviet.bo_bai").withStyle(ChatFormatting.GOLD));
                }
            });

    public static final RegistryObject<Item> BO_BAI_UNO = ITEMS.register("bo_bai_uno",
            () -> new Item(new Item.Properties().stacksTo(16)) {
                @Override
                public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
                    tooltip.add(Component.translatable("tooltip.tetviet.bo_bai_uno").withStyle(ChatFormatting.GOLD));
                }
            });

    public static final RegistryObject<Item> GAY_DAP_NIEU = ITEMS.register("gay_dap_nieu",
            () -> new GayDapNieuItem(new Item.Properties().stacksTo(1)));
}
