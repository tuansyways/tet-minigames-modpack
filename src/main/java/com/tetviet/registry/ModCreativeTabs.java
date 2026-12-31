package com.tetviet.registry;

import com.tetviet.TetVietMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, TetVietMod.MOD_ID);

    public static final RegistryObject<CreativeModeTab> TET_TAB = CREATIVE_MODE_TABS.register("tet_tab",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.tetviet"))
                    .icon(() -> new ItemStack(ModItems.XU_TET.get()))
                    .displayItems((params, out) -> {
                        out.accept(ModItems.CHIEU_COI_TET.get());
                        out.accept(ModItems.BO_BAI_TU_LO_KHO.get());
                        out.accept(ModItems.BAN_UNO.get());
                        out.accept(ModItems.BO_BAI_UNO.get());
                        out.accept(ModItems.BAN_BAU_CUA.get());
                        out.accept(ModItems.BAN_O_AN_QUAN.get());
                        out.accept(ModItems.BAN_CO_VUA.get());
                        out.accept(ModItems.BAN_CO_TUONG.get());
                        out.accept(ModItems.BAN_XOC_DIA.get());
                        out.accept(ModItems.BAN_VONG_QUAY.get());
                        out.accept(ModItems.NIEU_DAT_TET.get());
                        out.accept(ModItems.GAY_DAP_NIEU.get());
                        out.accept(ModItems.XU_TET.get());
                    })
                    .build());
}
