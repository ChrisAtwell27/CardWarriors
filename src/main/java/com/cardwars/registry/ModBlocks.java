package com.cardwars.registry;

import com.cardwars.CardWarsMod;
import com.cardwars.block.PlaymatBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, CardWarsMod.MODID);

    public static final RegistryObject<Block> CARD_WARS_PLAYMAT = BLOCKS.register(
            "card_wars_playmat",
            () -> new PlaymatBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLUE)
                    .strength(0.1f)
                    .noOcclusion()
                    .sound(SoundType.WOOL))
    );
}
