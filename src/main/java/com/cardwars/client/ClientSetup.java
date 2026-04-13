package com.cardwars.client;

import com.cardwars.CardWarsMod;
import com.cardwars.client.render.PlaymatBlockRenderer;
import com.cardwars.registry.ModBlockEntities;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

@Mod.EventBusSubscriber(modid = CardWarsMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    public static final Map<String, ModelResourceLocation> CREATURE_MODELS = new HashMap<>();

    static {
        CREATURE_MODELS.put("humanoid_creature", standalone("block/humanoid_creature"));
    }

    private static ModelResourceLocation standalone(String path) {
        return new ModelResourceLocation(new ResourceLocation(CardWarsMod.MODID, path), "standalone");
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.PLAYMAT.get(), ctx -> new PlaymatBlockRenderer());
    }

    @SubscribeEvent
    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        for (ModelResourceLocation mrl : CREATURE_MODELS.values()) {
            event.register(mrl);
        }
    }
}
