package com.tetviet.client.renderer;

import com.tetviet.minigame.TetSeatEntity;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

public class EmptySeatRenderer extends EntityRenderer<TetSeatEntity> {
    public EmptySeatRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public ResourceLocation getTextureLocation(TetSeatEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
