package com.cardwars.client;

import com.cardwars.CardWarsMod;
import com.cardwars.game.MatchPhase;
import com.cardwars.game.MatchState;
import com.cardwars.game.PlayerSide;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = CardWarsMod.MODID, value = Dist.CLIENT)
public class ClientCameraHandler {
    private static final double OVERLOOK_BACK = 1.0;
    private static final float EYE_HEIGHT = 1.62f;
    private static final double MAT_TOP_Y = 1.0 / 16.0;
    private static final int SNEAK_TICKS_TO_EXIT = 5;

    private static BlockPos seatedMat;
    private static ArmorStand cameraStand;
    private static boolean manuallyExited = false;
    private static int sneakTicks = 0;

    public static boolean isSeated() {
        return seatedMat != null;
    }

    public static boolean isManuallyExited() {
        return manuallyExited;
    }

    public static BlockPos getSeatedMat() {
        return seatedMat;
    }

    public static void notifyStateSync(BlockPos mat, MatchState state) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        PlayerSide side = state.sideOf(mc.player.getUUID());
        boolean hasSeat = side != null && state.phase() != MatchPhase.ENDED;

        if (!hasSeat) {
            if (mat.equals(seatedMat)) {
                unseat();
                if (state.sideOf(mc.player.getUUID()) == null) {
                    manuallyExited = false;
                }
            }
            return;
        }

        if (manuallyExited) return;

        if (!mat.equals(seatedMat)) {
            seatAt(mat, side);
        }
    }

    public static void reseat(BlockPos mat) {
        manuallyExited = false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        MatchState state = ClientMatchHolder.get(mat);
        if (state == null) return;
        PlayerSide side = state.sideOf(mc.player.getUUID());
        if (side == null || state.phase() == MatchPhase.ENDED) return;
        seatAt(mat, side);
    }

    private static void seatAt(BlockPos mat, PlayerSide side) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        if (cameraStand == null || cameraStand.level() != mc.level) {
            cameraStand = new ArmorStand(EntityType.ARMOR_STAND, mc.level);
            cameraStand.setInvisible(true);
            cameraStand.setNoGravity(true);
            cameraStand.setInvulnerable(true);
        }

        Pose pose = computePose(mat, side);
        applyPoseToStand(pose);
        primeInterpolation();

        mc.setCameraEntity(cameraStand);
        seatedMat = mat;
        sneakTicks = 0;
    }

    private static void unseat() {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.player != null) {
            mc.setCameraEntity(mc.player);
        }
        seatedMat = null;
        sneakTicks = 0;
    }

    private static void applyPoseToStand(Pose pose) {
        if (cameraStand == null) return;
        double standY = pose.py - cameraStand.getEyeHeight();
        cameraStand.setPos(pose.px, standY, pose.pz);
        cameraStand.setYRot(pose.yaw);
        cameraStand.setXRot(pose.pitch);
        cameraStand.setYHeadRot(pose.yaw);
    }

    private static void primeInterpolation() {
        if (cameraStand == null) return;
        cameraStand.xo = cameraStand.getX();
        cameraStand.yo = cameraStand.getY();
        cameraStand.zo = cameraStand.getZ();
        cameraStand.xRotO = cameraStand.getXRot();
        cameraStand.yRotO = cameraStand.getYRot();
        cameraStand.yHeadRotO = cameraStand.getYHeadRot();
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (seatedMat == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || cameraStand == null) return;
        MatchState state = ClientMatchHolder.get(seatedMat);
        if (state == null) return;
        PlayerSide side = state.sideOf(mc.player.getUUID());
        if (side == null || state.phase() == MatchPhase.ENDED) {
            unseat();
            return;
        }

        if (mc.options != null && mc.options.keyShift.isDown()) {
            sneakTicks++;
            if (sneakTicks >= SNEAK_TICKS_TO_EXIT) {
                manuallyExited = true;
                unseat();
                return;
            }
        } else {
            sneakTicks = 0;
        }

        primeInterpolation();
        Pose pose = computePose(seatedMat, side);
        applyPoseToStand(pose);
    }

    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (seatedMat == null) return;
        Input input = event.getInput();
        input.forwardImpulse = 0f;
        input.leftImpulse = 0f;
        input.up = false;
        input.down = false;
        input.left = false;
        input.right = false;
        input.jumping = false;
    }

    private static Pose computePose(BlockPos mat, PlayerSide side) {
        double cx = mat.getX() + 0.5;
        double cy = mat.getY() + MAT_TOP_Y;
        double cz = mat.getZ() + 0.5;

        double backZ;
        double aimZ;
        float yaw;
        if (side == PlayerSide.BLUE) {
            backZ = cz - 0.5 - OVERLOOK_BACK;
            aimZ = cz + 0.5;
            yaw = 0f;
        } else {
            backZ = cz + 0.5 + OVERLOOK_BACK;
            aimZ = cz - 0.5;
            yaw = 180f;
        }

        double camY = cy + EYE_HEIGHT;
        double horizDist = Math.abs(aimZ - backZ);
        float pitch = (float) Math.toDegrees(Math.atan2(EYE_HEIGHT, horizDist));

        return new Pose(cx, camY, backZ, yaw, pitch);
    }

    private record Pose(double px, double py, double pz, float yaw, float pitch) {}
}
