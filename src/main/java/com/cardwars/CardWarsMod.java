package com.cardwars;

import com.cardwars.network.ModNetwork;
import com.cardwars.registry.ModBlockEntities;
import com.cardwars.registry.ModBlocks;
import com.cardwars.registry.ModItems;
import com.cardwars.registry.ModTabs;
import com.mojang.logging.LogUtils;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(CardWarsMod.MODID)
public class CardWarsMod {
    public static final String MODID = "cardwars";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CardWarsMod(FMLJavaModLoadingContext context) {
        IEventBus bus = context.getModEventBus();
        ModBlocks.BLOCKS.register(bus);
        ModItems.ITEMS.register(bus);
        ModBlockEntities.BLOCK_ENTITIES.register(bus);
        ModTabs.TABS.register(bus);
        bus.addListener(CardWarsMod::commonSetup);
    }

    private static void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(ModNetwork::register);
    }
}
