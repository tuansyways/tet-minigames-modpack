package com.tetviet.registry;

import com.tetviet.TetVietMod;
import com.tetviet.minigame.TetSeatEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, TetVietMod.MOD_ID);

    public static final RegistryObject<EntityType<TetSeatEntity>> TET_SEAT = ENTITIES.register("tet_seat",
            () -> EntityType.Builder.<TetSeatEntity>of(TetSeatEntity::new, MobCategory.MISC)
                    .sized(0.01F, 0.01F)
                    .noSummon()
                    .clientTrackingRange(4)
                    .build("tet_seat"));
}
