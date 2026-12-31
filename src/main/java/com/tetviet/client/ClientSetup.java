package com.tetviet.client;

import com.tetviet.TetVietMod;
import com.tetviet.client.renderer.EmptySeatRenderer;
import com.tetviet.registry.ModEntities;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Pure Forge client setup — ZERO mixins and ZERO PlayerRenderer hooks (100% Yes Steve Model safe).
 */
@Mod.EventBusSubscriber(modid = TetVietMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.TET_SEAT.get(), EmptySeatRenderer::new);
    }
}
