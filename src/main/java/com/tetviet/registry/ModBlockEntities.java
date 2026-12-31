package com.tetviet.registry;

import com.tetviet.TetVietMod;
import com.tetviet.minigame.baucua.BauCuaBlockEntity;
import com.tetviet.minigame.card.CardTableBlockEntity;
import com.tetviet.minigame.chess.ChessBlockEntity;
import com.tetviet.minigame.oanquan.OAnQuanBlockEntity;
import com.tetviet.minigame.uno.UnoTableBlockEntity;
import com.tetviet.minigame.vongquay.VongQuayBlockEntity;
import com.tetviet.minigame.xiangqi.XiangqiBlockEntity;
import com.tetviet.minigame.xocdia.XocDiaBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, TetVietMod.MOD_ID);

    public static final RegistryObject<BlockEntityType<CardTableBlockEntity>> CARD_TABLE = BLOCK_ENTITIES.register("card_table",
            () -> BlockEntityType.Builder.of(CardTableBlockEntity::new, ModBlocks.CHIEU_COI_TET.get()).build(null));

    public static final RegistryObject<BlockEntityType<BauCuaBlockEntity>> BAU_CUA = BLOCK_ENTITIES.register("bau_cua",
            () -> BlockEntityType.Builder.of(BauCuaBlockEntity::new, ModBlocks.BAN_BAU_CUA.get()).build(null));

    public static final RegistryObject<BlockEntityType<OAnQuanBlockEntity>> O_AN_QUAN = BLOCK_ENTITIES.register("o_an_quan",
            () -> BlockEntityType.Builder.of(OAnQuanBlockEntity::new, ModBlocks.BAN_O_AN_QUAN.get()).build(null));

    public static final RegistryObject<BlockEntityType<XocDiaBlockEntity>> XOC_DIA = BLOCK_ENTITIES.register("xoc_dia",
            () -> BlockEntityType.Builder.of(XocDiaBlockEntity::new, ModBlocks.BAN_XOC_DIA.get()).build(null));

    public static final RegistryObject<BlockEntityType<VongQuayBlockEntity>> VONG_QUAY = BLOCK_ENTITIES.register("vong_quay",
            () -> BlockEntityType.Builder.of(VongQuayBlockEntity::new, ModBlocks.BAN_VONG_QUAY.get()).build(null));

    public static final RegistryObject<BlockEntityType<ChessBlockEntity>> CHESS = BLOCK_ENTITIES.register("chess",
            () -> BlockEntityType.Builder.of(ChessBlockEntity::new, ModBlocks.BAN_CO_VUA.get()).build(null));

    public static final RegistryObject<BlockEntityType<XiangqiBlockEntity>> XIANGQI = BLOCK_ENTITIES.register("xiangqi",
            () -> BlockEntityType.Builder.of(XiangqiBlockEntity::new, ModBlocks.BAN_CO_TUONG.get()).build(null));

    public static final RegistryObject<BlockEntityType<UnoTableBlockEntity>> UNO_TABLE = BLOCK_ENTITIES.register("uno_table",
            () -> BlockEntityType.Builder.of(UnoTableBlockEntity::new, ModBlocks.BAN_UNO.get()).build(null));
}
