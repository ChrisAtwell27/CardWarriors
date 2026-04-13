package com.cardwars.network;

import com.cardwars.block.PlaymatBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record AddBotPacket(BlockPos pos) {
    public static void encode(AddBotPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
    }

    public static AddBotPacket decode(FriendlyByteBuf buf) {
        return new AddBotPacket(buf.readBlockPos());
    }

    public static void handle(AddBotPacket msg, Supplier<NetworkEvent.Context> ctxSup) {
        NetworkEvent.Context ctx = ctxSup.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sp = ctx.getSender();
            if (sp == null) return;
            if (sp.level().getBlockEntity(msg.pos) instanceof PlaymatBlockEntity be) {
                be.addBot();
            }
        });
        ctx.setPacketHandled(true);
    }
}
