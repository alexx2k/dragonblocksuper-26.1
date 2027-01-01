package com.alex2k.dragonblocksuper.client.guard;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.player.PlayerModelType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Player arms that bend at the elbow. A vanilla arm is one solid box, so while blocking or using a move it is hidden
 * and drawn as a tube that folds at the elbow instead, wrapped in the same part of the skin.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class BentArms extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final float BEND = -1.75F;
    // The left hand leads, a little further out.
    private static final float LEAD_BEND = -1.5F;
    private static final float INWARD = 0.12F;
    // Pixels from the shoulder's pivot to the elbow, from the elbow to each end, and front to back.
    private static final float ELBOW = 4;
    private static final int HALF = 6;
    private static final int DEPTH = 4;

    private BentArms(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            var renderer = event.getPlayerRenderer(skin);
            if (renderer != null) {
                renderer.addLayer(new BentArms(renderer));
            }
        }
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state,
                       float yRot, float xRot) {
        Float raise = state.getRenderData(GuardPose.RAISE);
        ArmBends bends = raise != null ? null : state.getRenderData(ArmBends.KEY);
        if (raise == null && bends == null || state.isInvisible || state.isSpectator) {
            return;
        }
        boolean slim = state.skin.model() == PlayerModelType.SLIM;
        var type = RenderTypes.entityTranslucent(state.skin.body().texturePath());
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0);
        pose.pushPose();
        getParentModel().root().translateAndRotate(pose);
        // The pose has already turned these at the shoulder.
        for (boolean right : new boolean[]{true, false}) {
            float bend = raise != null ? guardBend(right, raise) : right ? bends.right() : bends.left();
            if (Float.isNaN(bend)) {
                continue;
            }
            ModelPart arm = right ? getParentModel().rightArm : getParentModel().leftArm;
            pose.pushPose();
            pose.translate(arm.x / 16, arm.y / 16, arm.z / 16);
            pose.mulPose(new Quaternionf().rotationZYX(arm.zRot, arm.yRot, arm.xRot));
            pose.scale(arm.xScale, 1, arm.zScale);
            draw(pose, collector, type, light, overlay, right, slim,
                    right ? state.showRightSleeve : state.showLeftSleeve, bend, raise != null ? raise : 0);
            pose.popPose();
        }
        pose.popPose();
    }

    static float guardBend(boolean right, float raise) {
        return (right ? BEND : LEAD_BEND) * raise;
    }

    /**
     * Draws one arm from a shoulder that is already in place and turned.
     *
     * @param inward how far the upper arm rolls in the shoulder, from 0 to 1
     */
    public static void draw(PoseStack pose, SubmitNodeCollector collector, RenderType type, int light, int overlay,
                            boolean right, boolean slim, boolean sleeve, float bend, float inward) {
        int width = slim ? 3 : 4;
        float centre = (right ? -1 : 1) * (slim ? 0.5F : 1.0F);
        pose.pushPose();
        pose.translate(centre / 16, ELBOW / 16, 0);
        // The upper arm rolls in the shoulder, so the elbow itself only ever folds one way.
        pose.mulPose(new Quaternionf().rotationY((right ? -INWARD : INWARD) * inward));
        collector.submitCustomGeometry(pose, type, (at, buffer) -> {
            new Tube(at, buffer, light, overlay, bend, width, 0).draw(right ? 40 : 32, right ? 16 : 48);
            if (sleeve) {
                // Vanilla sleeves stand a quarter pixel off the arm.
                new Tube(at, buffer, light, overlay, bend, width, 0.25F).draw(right ? 40 : 48, right ? 32 : 48);
            }
        });
        pose.popPose();
    }

    /**
     * An arm as one tube of three rings: shoulder, elbow and wrist. The elbow ring lies on the fold, shared by both
     * halves, so there is no gap and nothing overlaps at any angle. Measured in pixels from the middle of the elbow.
     */
    private record Tube(PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, float bend, int width,
                        float grow) {
        private void draw(int u, int v) {
            Vector3f[] shoulder = ring(-HALF - grow, false);
            Vector3f[] elbow = ring(0, true);
            Vector3f[] wrist = ring(HALF + grow, false);
            for (Vector3f corner : wrist) {
                corner.rotateX(bend);
            }
            int[] us = {u, u + DEPTH, u + DEPTH + width, u + 2 * DEPTH + width, u + 2 * DEPTH + 2 * width};
            for (int side = 0; side < 4; side++) {
                int next = (side + 1) % 4;
                sideFace(shoulder[side], shoulder[next], elbow[next], elbow[side], us[side], us[side + 1],
                        v + DEPTH, v + DEPTH + HALF);
                sideFace(elbow[side], elbow[next], wrist[next], wrist[side], us[side], us[side + 1],
                        v + DEPTH + HALF, v + DEPTH + 2 * HALF);
            }
            // The top of the shoulder, then the fist.
            face(shoulder[3], shoulder[0], shoulder[1], shoulder[2], us[1], us[2], v, v + DEPTH);
            face(wrist[2], wrist[1], wrist[0], wrist[3], us[2], us[2] + width, v + DEPTH, v);
        }

        /** Corners in the order the skin wraps around the arm. */
        private Vector3f[] ring(float y, boolean fold) {
            float x = width / 2.0F + grow;
            float z = DEPTH / 2.0F + grow;
            float slant = fold ? -z * (float) Math.tan(bend / 2) : 0;
            return new Vector3f[]{new Vector3f(-x, y + slant, z), new Vector3f(-x, y - slant, -z),
                    new Vector3f(x, y - slant, -z), new Vector3f(x, y + slant, z)};
        }

        private void sideFace(Vector3f a, Vector3f b, Vector3f c, Vector3f d, int u0, int u1, int v0, int v1) {
            face(b, a, d, c, u1, u0, v0, v1);
        }

        private void face(Vector3f a, Vector3f b, Vector3f c, Vector3f d, int u0, int u1, int v0, int v1) {
            // Across the diagonals, which holds up when the inside of the elbow gets short.
            Vector3f normal = new Vector3f(c).sub(a).cross(new Vector3f(d).sub(b)).normalize();
            vertex(a, u0, v0, normal);
            vertex(b, u1, v0, normal);
            vertex(c, u1, v1, normal);
            vertex(d, u0, v1, normal);
        }

        private void vertex(Vector3f at, int u, int v, Vector3f normal) {
            buffer.addVertex(pose, at.x / 16, at.y / 16, at.z / 16).setColor(-1).setUv(u / 64.0F, v / 64.0F)
                    .setOverlay(overlay).setLight(light).setNormal(pose, normal.x, normal.y, normal.z);
        }
    }
}
