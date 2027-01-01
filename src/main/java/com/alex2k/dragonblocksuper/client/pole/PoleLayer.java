package com.alex2k.dragonblocksuper.client.pole;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.guard.ArmBends;
import com.alex2k.dragonblocksuper.client.guard.GuardPose;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The Power Pole in a player's hands. An item model cannot grow past three blocks, and it would jump between one hand
 * and two, so this draws it from where the hand really is.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class PoleLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /**
     * @param reach how far it has grown past the hand, in pixels of the model
     * @param foot  where it stands in the model while it lifts someone, or null
     */
    record Held(@Nullable PoleFrame frame, boolean right, float reach, @Nullable Vector3f foot) {
    }

    public static final ContextKey<Held> HELD =
            new ContextKey<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "power_pole"));
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "textures/item/power_pole_wood.png");
    /** Two blocks when nobody asks it to grow. */
    static final float LENGTH = 32;
    private static final float HALF = 0.9F;
    /** How much of it is behind the hand: carried, ready to thrust, and standing. */
    private static final float TAIL = 13;
    private static final float THRUST_TAIL = 1.6F;
    private static final float PLANTED_TAIL = 3;
    /** Which way it points in a hanging arm. */
    private static final Vector3f CARRIED = new Vector3f(0, -0.35F, -1).normalize();

    private PoleLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            var renderer = event.getPlayerRenderer(skin);
            if (renderer != null) {
                renderer.addLayer(new PoleLayer(renderer));
            }
        }
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state,
                       float yRot, float xRot) {
        Held held = state.getRenderData(HELD);
        if (held == null || state.isInvisible || state.isSpectator || state.getRenderData(GuardPose.RAISE) != null) {
            return;
        }
        var model = getParentModel();
        var arm = held.right ? model.rightArm : model.leftArm;
        var bends = state.getRenderData(ArmBends.KEY);
        float bend = bends == null ? 0 : held.right ? bends.right() : bends.left();
        var turn = new Quaternionf().rotationZYX(arm.zRot, arm.yRot, arm.xRot);
        // Down the upper arm, then along the forearm to the middle of the fist.
        Vector3f hand = new Vector3f(0, 5, 0).rotateX(Float.isNaN(bend) ? 0 : bend).add(held.right ? -1 : 1, 4, 0)
                .mul(arm.xScale, 1, arm.zScale).rotate(turn).add(arm.x, arm.y, arm.z);
        Vector3f way = new Vector3f(CARRIED).rotate(turn);
        float tail = TAIL;
        float front = LENGTH - TAIL;
        var frame = held.frame;
        if (frame != null) {
            float amount = frame.amount();
            Vector3f aim = new Vector3f(0, 0, -1).rotateX(model.head.xRot * frame.follow())
                    .rotateY(model.head.yRot * frame.follow());
            turnTo(aim, frame.foot(), frame.planted());
            turnTo(way, aim, amount);
            tail = Mth.lerp(amount, tail, Mth.lerp(frame.planted(), THRUST_TAIL, PLANTED_TAIL));
            front = Math.max(LENGTH - tail, held.reach);
            if (held.foot != null) {
                front = Mth.lerp(amount, front, new Vector3f(held.foot).sub(hand).length());
            }
        }
        pose.pushPose();
        model.root().translateAndRotate(pose);
        draw(pose, collector, light, hand, way, tail, front);
        pose.popPose();
    }

    /** Turns one direction toward another by the short way round. */
    static void turnTo(Vector3f way, Vector3f to, float amount) {
        if (amount > 0) {
            way.rotate(new Quaternionf().slerp(new Quaternionf().rotationTo(way, to), amount)).normalize();
        }
    }

    /** Everything in sixteenths of a block. */
    static void draw(PoseStack pose, SubmitNodeCollector collector, int light, Vector3f hand, Vector3f way, float tail,
                     float front) {
        pose.pushPose();
        pose.translate(hand.x / 16, hand.y / 16, hand.z / 16);
        pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), way));
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(TEXTURE), (at, buffer) -> {
            // One texture for every block of length, so the wood never stretches.
            for (float y = -tail; y < front; y += 16) {
                sides(at, buffer, light, y, Math.min(front, y + 16));
            }
            end(at, buffer, light, -tail, -1);
            end(at, buffer, light, front, 1);
        });
        pose.popPose();
    }

    private static void sides(PoseStack.Pose pose, VertexConsumer buffer, int light, float from, float to) {
        float[][] corners = {{-HALF, -HALF}, {HALF, -HALF}, {HALF, HALF}, {-HALF, HALF}};
        float end = (to - from) / 16;
        for (int side = 0; side < 4; side++) {
            float[] a = corners[side];
            float[] b = corners[(side + 1) % 4];
            float nx = (a[0] + b[0]) / (2 * HALF);
            float nz = (a[1] + b[1]) / (2 * HALF);
            float u = side / 8.0F;
            vertex(pose, buffer, light, a[0], from, a[1], u, 0, nx, 0, nz);
            vertex(pose, buffer, light, a[0], to, a[1], u, end, nx, 0, nz);
            vertex(pose, buffer, light, b[0], to, b[1], u + 0.125F, end, nx, 0, nz);
            vertex(pose, buffer, light, b[0], from, b[1], u + 0.125F, 0, nx, 0, nz);
        }
    }

    private static void end(PoseStack.Pose pose, VertexConsumer buffer, int light, float y, int up) {
        vertex(pose, buffer, light, -HALF, y, -HALF * up, 0.5F, 0, 0, up, 0);
        vertex(pose, buffer, light, -HALF, y, HALF * up, 0.5F, 0.125F, 0, up, 0);
        vertex(pose, buffer, light, HALF, y, HALF * up, 0.625F, 0.125F, 0, up, 0);
        vertex(pose, buffer, light, HALF, y, -HALF * up, 0.625F, 0, 0, up, 0);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, int light, float x, float y, float z, float u,
                               float v, float nx, float ny, float nz) {
        buffer.addVertex(pose, x / 16, y / 16, z / 16).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, nx, ny, nz);
    }
}
