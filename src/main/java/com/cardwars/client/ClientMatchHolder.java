package com.cardwars.client;

import com.cardwars.game.MatchState;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

import java.util.HashMap;
import java.util.Map;

public class ClientMatchHolder {
    private static final Map<BlockPos, MatchState> STATES = new HashMap<>();

    public static MatchState get(BlockPos pos) {
        return STATES.get(pos);
    }

    public static void onSync(BlockPos pos, CompoundTag tag) {
        if (tag == null) return;
        MatchState state = STATES.computeIfAbsent(pos, p -> new MatchState());
        state.fromTag(tag);
        ClientCameraHandler.notifyStateSync(pos, state);
    }
}
