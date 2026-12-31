package com.tetviet.registry;

import com.tetviet.TetVietMod;
import com.tetviet.minigame.baucua.BauCuaBlock;
import com.tetviet.minigame.card.CardTableBlock;
import com.tetviet.minigame.chess.ChessBlock;
import com.tetviet.minigame.dapnieu.NieuDatBlock;
import com.tetviet.minigame.oanquan.OAnQuanBlock;
import com.tetviet.minigame.uno.UnoTableBlock;
import com.tetviet.minigame.vongquay.VongQuayBlock;
import com.tetviet.minigame.xiangqi.XiangqiBlock;
import com.tetviet.minigame.xocdia.XocDiaBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, TetVietMod.MOD_ID);

    public static final RegistryObject<Block> CHIEU_COI_TET = BLOCKS.register("chieu_coi_tet",
            () -> new CardTableBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(0.6F).noOcclusion().sound(SoundType.WOOL)));

    public static final RegistryObject<Block> BAN_BAU_CUA = BLOCKS.register("ban_bau_cua",
            () -> new BauCuaBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.2F).noOcclusion().sound(SoundType.WOOD)));

    public static final RegistryObject<Block> BAN_O_AN_QUAN = BLOCKS.register("ban_o_an_quan",
            () -> new OAnQuanBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.2F).noOcclusion().sound(SoundType.WOOD)));

    public static final RegistryObject<Block> BAN_XOC_DIA = BLOCKS.register("ban_xoc_dia",
            () -> new XocDiaBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(1.2F).noOcclusion().sound(SoundType.WOOD)));

    public static final RegistryObject<Block> BAN_VONG_QUAY = BLOCKS.register("ban_vong_quay",
            () -> new VongQuayBlock(BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(1.2F).lightLevel(s -> 7).noOcclusion().sound(SoundType.WOOD)));

    public static final RegistryObject<Block> NIEU_DAT_TET = BLOCKS.register("nieu_dat_tet",
            () -> new NieuDatBlock(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(0.4F).noOcclusion().sound(SoundType.DECORATED_POT)));

    public static final RegistryObject<Block> BAN_CO_VUA = BLOCKS.register("ban_co_vua",
            () -> new ChessBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.2F).noOcclusion().sound(SoundType.WOOD)));

    public static final RegistryObject<Block> BAN_CO_TUONG = BLOCKS.register("ban_co_tuong",
            () -> new XiangqiBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.2F).noOcclusion().sound(SoundType.WOOD)));

    public static final RegistryObject<Block> BAN_UNO = BLOCKS.register("ban_uno",
            () -> new UnoTableBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(1.2F).noOcclusion().sound(SoundType.WOOD)));
}
