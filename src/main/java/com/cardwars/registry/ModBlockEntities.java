package com.cardwars.registry;

import com.cardwars.CardWarsMod;
import com.cardwars.block.PlaymatBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, CardWarsMod.MODID);

    public static final RegistryObject<BlockEntityType<PlaymatBlockEntity>> PLAYMAT =
            BLOCK_ENTITIES.register("card_wars_playmat",
                    () -> BlockEntityType.Builder.of(
                            PlaymatBlockEntity::new,
                            ModBlocks.CARD_WARS_PLAYMAT.get()
                    ).build(null));
}
