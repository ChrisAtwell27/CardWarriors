package com.cardwars.registry;

import com.cardwars.CardWarsMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class ModTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CardWarsMod.MODID);

    public static final RegistryObject<CreativeModeTab> CARD_WARS_TAB = TABS.register("card_wars",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.cardwars.card_wars"))
                    .icon(() -> ModItems.CARD_WARS_PLAYMAT.get().getDefaultInstance())
                    .displayItems((params, out) -> out.accept(ModItems.CARD_WARS_PLAYMAT.get()))
                    .build());
}
