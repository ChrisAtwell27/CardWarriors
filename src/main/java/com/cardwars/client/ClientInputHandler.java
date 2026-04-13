package com.cardwars.client;

import com.cardwars.CardWarsMod;
import com.cardwars.block.PlaymatBlockEntity;
import com.cardwars.game.MatchPhase;
import com.cardwars.game.MatchState;
import com.cardwars.game.PlayerSide;
import com.cardwars.network.AddBotPacket;
import com.cardwars.network.EndTurnPacket;
import com.cardwars.network.ModNetwork;
import com.cardwars.network.PlayCardPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

@Mod.EventBusSubscriber(modid = CardWarsMod.MODID, value = Dist.CLIENT)
public class ClientInputHandler {
    public static final double BLUE_HAND_Z_MIN = 0.00;
    public static final double BLUE_HAND_Z_MAX = 0.15;
    public static final double BLUE_LANE_Z_MIN = 0.17;
    public static final double BLUE_LANE_Z_MAX = 0.40;

    public static final double CORN_HAND_Z_MIN = 0.85;
    public static final double CORN_HAND_Z_MAX = 1.00;
    public static final double CORN_LANE_Z_MIN = 0.60;
    public static final double CORN_LANE_Z_MAX = 0.83;

    public static final double END_TURN_Z_MIN = 0.43;
    public static final double END_TURN_Z_MAX = 0.57;
    public static final double END_TURN_X_MIN = 0.30;
    public static final double END_TURN_X_MAX = 0.70;

    private static int selectedHand = -1;

    public static int getSelectedHand() {
        return selectedHand;
    }

    public static void clearSelection() {
        selectedHand = -1;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        if (!level.isClientSide) return;

        BlockPos seatedPos = ClientCameraHandler.getSeatedMat();
        if (seatedPos != null) {
            if (handleSeatedClick(seatedPos, event.getHitVec())) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
            }
            return;
        }

        BlockPos pos = event.getPos();
        if (!(level.getBlockEntity(pos) instanceof PlaymatBlockEntity)) return;

        MatchState state = ClientMatchHolder.get(pos);
        if (state == null) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        UUID uuid = mc.player.getUUID();
        PlayerSide side = state.sideOf(uuid);

        if (ClientCameraHandler.isManuallyExited() && side != null
                && state.phase() != MatchPhase.ENDED) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            ClientCameraHandler.reseat(pos);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRightClickEmpty(PlayerInteractEvent.RightClickEmpty event) {
        if (event.getLevel() == null || !event.getLevel().isClientSide) return;
        BlockPos seatedPos = ClientCameraHandler.getSeatedMat();
        if (seatedPos == null) return;
        handleSeatedClick(seatedPos, null);
    }

    private static boolean handleSeatedClick(BlockPos seatedPos, net.minecraft.world.phys.BlockHitResult hit) {
        MatchState state = ClientMatchHolder.get(seatedPos);
        if (state == null) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        PlayerSide side = state.sideOf(mc.player.getUUID());
        if (side == null) return false;

        if (state.phase() == MatchPhase.WAITING) {
            ModNetwork.CHANNEL.sendToServer(new AddBotPacket(seatedPos));
            return true;
        }

        if (state.phase() != MatchPhase.PLAYING) return false;

        if (hit == null || !hit.getBlockPos().equals(seatedPos)) return false;
        Vec3 loc = hit.getLocation();
        double lx = loc.x - seatedPos.getX();
        double lz = loc.z - seatedPos.getZ();

        if (lx >= END_TURN_X_MIN && lx <= END_TURN_X_MAX
                && lz >= END_TURN_Z_MIN && lz <= END_TURN_Z_MAX) {
            if (state.currentTurn() == side) {
                ModNetwork.CHANNEL.sendToServer(new EndTurnPacket(seatedPos));
            }
            return true;
        }

        double handZMin = (side == PlayerSide.BLUE) ? BLUE_HAND_Z_MIN : CORN_HAND_Z_MIN;
        double handZMax = (side == PlayerSide.BLUE) ? BLUE_HAND_Z_MAX : CORN_HAND_Z_MAX;
        double laneZMin = (side == PlayerSide.BLUE) ? BLUE_LANE_Z_MIN : CORN_LANE_Z_MIN;
        double laneZMax = (side == PlayerSide.BLUE) ? BLUE_LANE_Z_MAX : CORN_LANE_Z_MAX;

        int handSize = state.hand(side).size();
        if (lz >= handZMin && lz <= handZMax && handSize > 0) {
            int idx = (int) Math.floor(lx * handSize);
            idx = Math.max(0, Math.min(handSize - 1, idx));
            selectedHand = (selectedHand == idx) ? -1 : idx;
            return true;
        }

        if (lz >= laneZMin && lz <= laneZMax) {
            int laneIdx = (int) Math.floor(lx * MatchState.LANES);
            laneIdx = Math.max(0, Math.min(MatchState.LANES - 1, laneIdx));
            if (selectedHand >= 0 && selectedHand < state.hand(side).size()
                    && state.currentTurn() == side) {
                ModNetwork.CHANNEL.sendToServer(new PlayCardPacket(seatedPos, selectedHand, laneIdx));
                selectedHand = -1;
            }
            return true;
        }

        return false;
    }
}
