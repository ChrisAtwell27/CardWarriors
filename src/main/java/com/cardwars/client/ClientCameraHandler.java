package com.cardwars.client;

import com.cardwars.CardWarsMod;
import com.cardwars.game.MatchPhase;
import com.cardwars.game.MatchState;
import com.cardwars.game.PlayerSide;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = CardWarsMod.MODID, value = Dist.CLIENT)
public class ClientCameraHandler {
    private static final double OVERLOOK_HEIGHT = 1.8;
    private static final double OVERLOOK_BACK = 1.4;
    private static final float EYE_HEIGHT = 1.62f;
    private static final double MAT_TOP_Y = 1.0 / 16.0;

    private static BlockPos seatedMat;

    public static boolean isSeated() {
        return seatedMat != null;
    }

    public static void notifyStateSync(BlockPos mat, MatchState state) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        PlayerSide side = state.sideOf(mc.player.getUUID());
        boolean shouldBeSeated = side != null && state.phase() != MatchPhase.ENDED;

        if (shouldBeSeated) {
            if (!mat.equals(seatedMat)) {
                seatedMat = mat;
                Pose pose = computePose(mat, side);
                mc.player.moveTo(pose.px, pose.py, pose.pz, pose.yaw, pose.pitch);
                mc.player.setDeltaMovement(Vec3.ZERO);
                mc.player.fallDistance = 0f;
            }
        } else {
            if (mat.equals(seatedMat)) {
                seatedMat = null;
            }
        }
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (seatedMat == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        MatchState state = ClientMatchHolder.get(seatedMat);
        if (state == null) return;
        PlayerSide side = state.sideOf(mc.player.getUUID());
        if (side == null || state.phase() == MatchPhase.ENDED) {
            seatedMat = null;
            return;
        }
        Pose pose = computePose(seatedMat, side);
        event.setYaw(pose.yaw);
        event.setPitch(pose.pitch);
        event.setRoll(0f);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (seatedMat == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        MatchState state = ClientMatchHolder.get(seatedMat);
        if (state == null) return;
        PlayerSide side = state.sideOf(mc.player.getUUID());
        if (side == null || state.phase() == MatchPhase.ENDED) {
            seatedMat = null;
            return;
        }

        Pose pose = computePose(seatedMat, side);
        mc.player.setPos(pose.px, pose.py, pose.pz);
        mc.player.setYRot(pose.yaw);
        mc.player.setXRot(pose.pitch);
        mc.player.yRotO = pose.yaw;
        mc.player.xRotO = pose.pitch;
        mc.player.setYHeadRot(pose.yaw);
        mc.player.setDeltaMovement(Vec3.ZERO);
        mc.player.fallDistance = 0f;
    }

    private static Pose computePose(BlockPos mat, PlayerSide side) {
        double cx = mat.getX() + 0.5;
        double cy = mat.getY() + MAT_TOP_Y;
        double cz = mat.getZ() + 0.5;

        double backZ;
        float yaw;
        if (side == PlayerSide.BLUE) {
            backZ = cz - 0.5 - OVERLOOK_BACK;
            yaw = 0f;
        } else {
            backZ = cz + 0.5 + OVERLOOK_BACK;
            yaw = 180f;
        }

        double camY = cy + OVERLOOK_HEIGHT;
        double dy = camY - cy;
        double horizDist = Math.abs(backZ - cz);
        float pitch = (float) Math.toDegrees(Math.atan2(dy, horizDist));

        double feetY = camY - EYE_HEIGHT;
        return new Pose(cx, feetY, backZ, yaw, pitch);
    }

    private record Pose(double px, double py, double pz, float yaw, float pitch) {}
}
