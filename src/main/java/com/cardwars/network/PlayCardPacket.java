package com.cardwars.network;

import com.cardwars.block.PlaymatBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record PlayCardPacket(BlockPos pos, int handIndex, int lane) {
    public static void encode(PlayCardPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeVarInt(msg.handIndex);
        buf.writeVarInt(msg.lane);
    }

    public static PlayCardPacket decode(FriendlyByteBuf buf) {
        return new PlayCardPacket(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(PlayCardPacket msg, Supplier<NetworkEvent.Context> ctxSup) {
        NetworkEvent.Context ctx = ctxSup.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sp = ctx.getSender();
            if (sp == null) return;
            if (sp.level().getBlockEntity(msg.pos) instanceof PlaymatBlockEntity be) {
                be.tryPlayCard(sp, msg.handIndex, msg.lane);
            }
        });
        ctx.setPacketHandled(true);
    }
}
