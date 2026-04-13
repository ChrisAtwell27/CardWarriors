package com.cardwars.registry;

import com.cardwars.CardWarsMod;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, CardWarsMod.MODID);

    public static final RegistryObject<Item> CARD_WARS_PLAYMAT = ITEMS.register(
            "card_wars_playmat",
            () -> new BlockItem(ModBlocks.CARD_WARS_PLAYMAT.get(), new Item.Properties())
    );
}
