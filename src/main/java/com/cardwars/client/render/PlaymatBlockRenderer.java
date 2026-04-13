package com.cardwars.client.render;

import com.cardwars.CardWarsMod;
import com.cardwars.block.PlaymatBlockEntity;
import com.cardwars.client.ClientInputHandler;
import com.cardwars.client.ClientSetup;
import com.cardwars.game.Card;
import com.cardwars.game.Cards;
import com.cardwars.game.Lane;
import com.cardwars.game.MatchPhase;
import com.cardwars.game.MatchState;
import com.cardwars.game.PlayerSide;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class PlaymatBlockRenderer implements BlockEntityRenderer<PlaymatBlockEntity> {
    private static final double MAT_TOP_Y = 1.0 / 16.0;
    private static final double CREATURE_HALF = 0.06;
    private static final double CREATURE_HEIGHT = 0.18;

    private static final float HAND_CARD_W = 0.12f;
    private static final float HAND_CARD_D = 0.165f;

    private static final ResourceLocation CARD_TEX =
            new ResourceLocation(CardWarsMod.MODID, "textures/gui/test_card.png");

    public PlaymatBlockRenderer() {}

    public PlaymatBlockRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(PlaymatBlockEntity be, float partialTicks, PoseStack ps, MultiBufferSource buf,
                       int light, int overlay) {
        MatchState state = be.getMatch();
        if (state.phase() == MatchPhase.WAITING) {
            drawCenteredLabel(ps, buf, 0.5, 0.5, "Right-click a side to join", 0xFFFF55);
            drawCenteredLabel(ps, buf, 0.5, 0.58, "(then right-click again to add a bot)", 0xAAAAAA);
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        PlayerSide me = null;
        if (mc.player != null) {
            UUID uuid = mc.player.getUUID();
            me = state.sideOf(uuid);
        }

        int hoveredLane = -1;
        PlayerSide hoveredSide = null;
        double bestDist = Double.MAX_VALUE;
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        Vec3 look = mc.getCameraEntity() != null
                ? mc.getCameraEntity().getViewVector(partialTicks)
                : new Vec3(0, 0, 1);
        Vec3 end = eye.add(look.scale(8.0));
        BlockPos pos = be.getBlockPos();

        for (int i = 0; i < MatchState.LANES; i++) {
            Lane lane = state.getLane(i);
            for (PlayerSide side : PlayerSide.values()) {
                int cardId = lane.getCreature(side);
                if (cardId < 0) continue;
                double cx = laneX(i);
                double cz = laneZ(side);
                AABB box = new AABB(
                        pos.getX() + cx - CREATURE_HALF,
                        pos.getY() + MAT_TOP_Y,
                        pos.getZ() + cz - CREATURE_HALF,
                        pos.getX() + cx + CREATURE_HALF,
                        pos.getY() + MAT_TOP_Y + CREATURE_HEIGHT,
                        pos.getZ() + cz + CREATURE_HALF
                );
                Optional<Vec3> hit = box.clip(eye, end);
                if (hit.isPresent()) {
                    double d = hit.get().distanceToSqr(eye);
                    if (d < bestDist) {
                        bestDist = d;
                        hoveredLane = i;
                        hoveredSide = side;
                    }
                }
                renderCreature(ps, buf, cardId, cx, cz, light, overlay);
            }
        }

        if (hoveredLane >= 0) {
            Lane lane = state.getLane(hoveredLane);
            int cardId = lane.getCreature(hoveredSide);
            Card card = Cards.get(cardId);
            if (card != null) {
                int curHp = lane.getCreatureHp(hoveredSide);
                drawCenteredLabel(ps, buf,
                        laneX(hoveredLane),
                        laneZ(hoveredSide) + (hoveredSide == PlayerSide.BLUE ? 0.08 : -0.08),
                        card.name() + "  ATK " + card.attack() + "  HP " + curHp + "/" + card.hp(),
                        0xFFFFFF);
            }
        }

        PlayerSide opp = me == null ? PlayerSide.CORN : me.opposite();
        drawCenteredLabel(ps, buf, 0.5,
                (opp == PlayerSide.BLUE) ? 0.08 : 0.92,
                "Opp HP " + state.hp(opp) + "   Hand " + state.hand(opp).size(),
                0xFF6666);

        if (me != null) {
            drawCenteredLabel(ps, buf, 0.5,
                    (me == PlayerSide.BLUE) ? 0.22 : 0.78,
                    "HP " + state.hp(me) + "   AP " + state.ap(me),
                    0x66FF66);

            String turnText;
            int turnColor;
            if (state.phase() == MatchPhase.ENDED) {
                turnText = "MATCH OVER";
                turnColor = 0xFFFF55;
            } else if (state.currentTurn() == me) {
                turnText = "> YOUR TURN <";
                turnColor = 0xFFFFFF;
            } else {
                turnText = "(opponent's turn)";
                turnColor = 0x888888;
            }
            drawCenteredLabel(ps, buf, 0.5, 0.37, turnText, turnColor);

            int endColor = (state.currentTurn() == me && state.phase() == MatchPhase.PLAYING)
                    ? 0xFFFF55 : 0x666666;
            drawCenteredLabel(ps, buf, 0.5, 0.5, "[ END TURN ]", endColor);

            renderHand(ps, buf, state, me, light, overlay);
        }
    }

    private void renderHand(PoseStack ps, MultiBufferSource buf, MatchState state, PlayerSide me,
                            int light, int overlay) {
        List<Integer> hand = state.hand(me);
        int n = hand.size();
        if (n == 0) return;

        double handZCenter = (me == PlayerSide.BLUE) ? 0.08 : 0.92;
        int selected = ClientInputHandler.getSelectedHand();

        VertexConsumer vc = buf.getBuffer(RenderType.entityCutout(CARD_TEX));

        for (int i = 0; i < n; i++) {
            double slotXCenter = (i + 0.5) / n;
            float x0 = (float) (slotXCenter - HAND_CARD_W / 2.0);
            float x1 = (float) (slotXCenter + HAND_CARD_W / 2.0);
            float z0 = (float) (handZCenter - HAND_CARD_D / 2.0);
            float z1 = (float) (handZCenter + HAND_CARD_D / 2.0);
            float y = (float) (MAT_TOP_Y + 0.001 + (i == selected ? 0.02 : 0.0));

            int rgb = (i == selected) ? 0xFFFFAA55 : 0xFFFFFFFF;
            drawCardQuad(ps, vc, x0, y, z0, x1, y, z1, rgb, light, overlay);

            Card c = Cards.get(hand.get(i));
            if (c != null) {
                int color = (i == selected) ? 0xFFFF55 : 0xFFFFFF;
                drawCenteredLabel(ps, buf, slotXCenter,
                        handZCenter + (me == PlayerSide.BLUE ? 0.10 : -0.10),
                        c.name() + " (" + c.cost() + ")",
                        color);
            }
        }
    }

    private void drawCardQuad(PoseStack ps, VertexConsumer vc,
                              float x0, float y, float z0,
                              float x1, float y1, float z1,
                              int argb, int light, int overlay) {
        PoseStack.Pose pose = ps.last();
        Matrix4f m = pose.pose();
        Matrix3f n = pose.normal();
        int a = (argb >> 24) & 0xFF;
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;

        vc.vertex(m, x0, y, z0).color(r, g, b, a).uv(0f, 0f)
                .overlayCoords(overlay).uv2(light).normal(n, 0f, 1f, 0f).endVertex();
        vc.vertex(m, x0, y, z1).color(r, g, b, a).uv(0f, 1f)
                .overlayCoords(overlay).uv2(light).normal(n, 0f, 1f, 0f).endVertex();
        vc.vertex(m, x1, y1, z1).color(r, g, b, a).uv(1f, 1f)
                .overlayCoords(overlay).uv2(light).normal(n, 0f, 1f, 0f).endVertex();
        vc.vertex(m, x1, y1, z0).color(r, g, b, a).uv(1f, 0f)
                .overlayCoords(overlay).uv2(light).normal(n, 0f, 1f, 0f).endVertex();
    }

    private static double laneX(int laneIdx) {
        return (laneIdx + 0.5) * (1.0 / MatchState.LANES);
    }

    private static double laneZ(PlayerSide side) {
        return side == PlayerSide.BLUE ? 0.29 : 0.71;
    }

    private void renderCreature(PoseStack ps, MultiBufferSource buf, int cardId,
                                double cx, double cz, int light, int overlay) {
        Card card = Cards.get(cardId);
        if (card == null) return;
        ModelResourceLocation mrl = ClientSetup.CREATURE_MODELS.get(card.modelId());
        if (mrl == null) return;
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(mrl);

        ps.pushPose();
        ps.translate(cx - 0.5, MAT_TOP_Y, cz - 0.5);
        VertexConsumer vc = buf.getBuffer(RenderType.cutout());
        ModelBlockRenderer mbr = Minecraft.getInstance().getBlockRenderer().getModelRenderer();
        mbr.renderModel(ps.last(), vc, null, model, 1f, 1f, 1f, light, overlay);
        ps.popPose();
    }

    private void drawCenteredLabel(PoseStack ps, MultiBufferSource buf, double cx, double cz,
                                   String text, int color) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;

        ps.pushPose();
        ps.translate(cx, MAT_TOP_Y + 0.25, cz);
        ps.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        ps.scale(-0.01f, -0.01f, 0.01f);

        Matrix4f matrix = ps.last().pose();
        float w = -font.width(text) / 2f;

        font.drawInBatch(text, w, 0, color, false, matrix, buf,
                Font.DisplayMode.SEE_THROUGH, 0x80000000, LightTexture.FULL_BRIGHT);

        ps.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(PlaymatBlockEntity be) {
        return false;
    }

    @Override
    public int getViewDistance() {
        return 32;
    }
}
