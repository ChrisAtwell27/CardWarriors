package com.cardwars.network;

import com.cardwars.CardWarsMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public class ModNetwork {
    private static final String PROTOCOL = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(CardWarsMod.MODID, "main"),
            () -> PROTOCOL,
            PROTOCOL::equals,
            PROTOCOL::equals
    );

    private static int nextId = 0;

    public static void register() {
        CHANNEL.registerMessage(nextId++, PlayCardPacket.class,
                PlayCardPacket::encode, PlayCardPacket::decode, PlayCardPacket::handle);
        CHANNEL.registerMessage(nextId++, EndTurnPacket.class,
                EndTurnPacket::encode, EndTurnPacket::decode, EndTurnPacket::handle);
        CHANNEL.registerMessage(nextId++, SyncMatchStatePacket.class,
                SyncMatchStatePacket::encode, SyncMatchStatePacket::decode, SyncMatchStatePacket::handle);
        CHANNEL.registerMessage(nextId++, AddBotPacket.class,
                AddBotPacket::encode, AddBotPacket::decode, AddBotPacket::handle);
    }
}
