package com.alex2k.dragonblocksuper.client.ki;

import com.alex2k.dragonblocksuper.client.aura.AuraPainter;
import com.alex2k.dragonblocksuper.entity.ki.KiBurstEntity;
import com.alex2k.dragonblocksuper.move.MoveTrim;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.AABB;

/** A growing shell of flames, with more running along the ground for a fighter's own burst. */
public final class KiBurstRenderer extends EntityRenderer<KiBurstEntity, KiBurstRenderer.State> {
    /** From the middle of a player to their feet. */
    private static final float FEET = -0.85F;
    private static final float GLARE_DEPTH = 1.1F;

    public static final class State extends EntityRenderState {
        private int color;
        private int core;
        private int seed;
        private float radius;
        private MoveTrim trim = MoveTrim.CLASSIC;
        private float full;
        private float fade;
        private float flash;
        private boolean ground;
        private boolean glare;
    }

    public KiBurstRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(KiBurstEntity entity) {
        return entity.getBoundingBox().inflate(entity.getRadius() * 1.4);
    }

    @Override
    public void extractRenderState(KiBurstEntity entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        float age = entity.tickCount + partialTick;
        state.color = entity.getColour();
        state.core = entity.getCore();
        state.seed = entity.getId();
        state.trim = entity.trim();
        state.full = entity.getRadius();
        // Drifts on a little while it fades, so it never stops dead.
        float over = Math.max(0, age - entity.growTicks()) / KiBurstEntity.FADE_TICKS;
        state.radius = state.full * (entity.growth(age) + 0.08F * over);
        state.fade = Math.clamp(1 - over, 0.0F, 1.0F);
        state.flash = Math.clamp(1 - age / (entity.growTicks() * 1.1F), 0.0F, 1.0F);
        state.ground = entity.alongGround();
        state.glare = entity.isGlare();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.fade <= 0 || state.radius < 0.02F) {
            return;
        }
        float time = AuraPainter.seconds();
        double dx = state.x - camera.pos.x;
        double dy = state.y - camera.pos.y;
        double dz = state.z - camera.pos.z;
        float distance = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        // Seen from inside, a shell facing the camera would only be a wall of colour. Let the ground flames show it.
        float outside = Math.clamp((distance - state.radius * 1.05F) / Math.max(0.5F, state.radius * 0.35F), 0.0F, 1.0F);
        if (outside > 0) {
            poseStack.pushPose();
            if (state.glare) {
                // Behind the fighter, whose own hair would otherwise cut through it.
                float back = GLARE_DEPTH / Math.max(0.5F, distance);
                poseStack.translate(dx * back, dy * back, dz * back);
            }
            KiPlane.facing(poseStack, collector, camera.orientation, sink -> new KiFlames(sink).shell(state.trim, state.radius,
                    state.color, state.core, state.fade * outside, state.flash,
                    state.ground ? -FEET * 1.1F : state.radius, time, state.seed));
            poseStack.popPose();
        }
        if (state.ground || !state.glare && outside < 1 && state.full >= 2) {
            float height = Math.min(1.5F, 0.5F + state.full * 0.18F);
            poseStack.pushPose();
            poseStack.translate(0, state.ground ? FEET : 0, 0);
            collector.order(KiPlane.ORDER).submitCustomGeometry(poseStack, KiPlane.FLAMES, (pose, buffer) ->
                    GroundFlames.draw((x, y, z, argb) -> buffer.addVertex(pose, x, y, z).setColor(argb),
                            state.radius, height, state.color, state.fade, time, state.seed));
            poseStack.popPose();
        }
        super.submit(state, poseStack, collector, camera);
    }
}
