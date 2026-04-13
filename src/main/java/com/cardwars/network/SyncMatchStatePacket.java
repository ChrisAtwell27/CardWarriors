package com.cardwars.network;

import com.cardwars.client.ClientMatchHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record SyncMatchStatePacket(BlockPos pos, CompoundTag state) {
    public static void encode(SyncMatchStatePacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
        buf.writeNbt(msg.state);
    }

    public static SyncMatchStatePacket decode(FriendlyByteBuf buf) {
        return new SyncMatchStatePacket(buf.readBlockPos(), buf.readNbt());
    }

    public static void handle(SyncMatchStatePacket msg, Supplier<NetworkEvent.Context> ctxSup) {
        NetworkEvent.Context ctx = ctxSup.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientMatchHolder.onSync(msg.pos, msg.state)));
        ctx.setPacketHandled(true);
    }
}
