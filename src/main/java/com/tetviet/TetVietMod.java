package com.tetviet;

import com.mojang.logging.LogUtils;
import com.tetviet.network.ModNetwork;
import com.tetviet.registry.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(TetVietMod.MOD_ID)
public class TetVietMod {
    public static final String MOD_ID = "tetviet";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TetVietMod() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModEntities.ENTITIES.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);

        modEventBus.addListener(this::commonSetup);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(ModNetwork::register);
        LOGGER.info("Tet Viet Mini-Games Mod 2.0.0 initialized (100% Yes Steve Model compatible - zero mixins).");
    }
}
