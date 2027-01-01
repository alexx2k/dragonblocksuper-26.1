package com.alex2k.dragonblocksuper.client.ki;

import com.alex2k.dragonblocksuper.client.aura.AuraPainter;
import com.alex2k.dragonblocksuper.entity.ki.KiProjectileEntity;
import com.alex2k.dragonblocksuper.move.MoveTrim;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Blasts and bombs: a flaming ball whose flames stream behind it. */
public final class KiProjectileRenderer extends EntityRenderer<KiProjectileEntity, KiProjectileRenderer.State> {
    public static final class State extends EntityRenderState {
        private int color;
        private int core;
        private int seed;
        private float size;
        private MoveTrim trim = MoveTrim.CLASSIC;
        private boolean disc;
        private Vec3 motion = Vec3.ZERO;
    }

    public KiProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    /** How much of the radius is a closed surface, for each shape. */
    static float solid(MoveTrim trim) {
        return switch (trim.form()) {
            case ROUND -> 1;
            case LANCE, STAR -> 0.6F;
            case RING -> 0.3F;
        };
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(KiProjectileEntity entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.color = entity.getColour();
        state.core = entity.getCore();
        state.size = entity.getSize();
        state.seed = entity.getId();
        state.trim = entity.trim();
        state.disc = entity.isDisc();
        state.motion = entity.getDeltaMovement();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0, state.boundingBoxHeight / 2, 0);
        // How the flight looks on screen decides which way the flames stream, and how much.
        var back = state.motion.lengthSqr() < 1.0E-4 ? Vec3.ZERO : state.motion.normalize().reverse();
        float x = new Vector3f(1, 0, 0).rotate(camera.orientation).dot((float) back.x, (float) back.y, (float) back.z);
        float y = new Vector3f(0, 1, 0).rotate(camera.orientation).dot((float) back.x, (float) back.y, (float) back.z);
        float across = (float) Math.sqrt(x * x + y * y);
        float speed = (float) Math.min(1, state.motion.length());
        float time = AuraPainter.seconds();
        // Small ones are drawn a little larger than they are, so they read from afar.
        float radius = state.size * (state.size < 0.5F ? 1.15F : 1);
        float tailX = across < 0.01F ? 0 : x / across;
        float tailY = across < 0.01F ? 0 : y / across;
        if (state.disc) {
            // Lies flat, so from the side a thin line of light stands in for its edge.
            KiPlane.facing(poseStack, collector, camera.orientation, sink -> {
                var flames = new KiFlames(sink);
                // Small enough to stay inside the blade: only its trail shows.
                flames.energy(state.trim.with(MoveTrim.Form.ROUND), 0, 0, radius * 0.14F, state.color, state.core, 0.55F,
                        time, state.seed, tailX, tailY, across * speed * 1.5F, radius * 4.5F);
                flames.blade(0, 0, radius, 0.10F, state.color, state.core, 1, time);
            });
            KiPlane.on(poseStack, collector, new Vector3f(1, 0, 0), new Vector3f(0, 0, 1), sink ->
                    new KiFlames(sink).blade(0, 0, radius, 1, state.color, state.core, 1, time));
            poseStack.popPose();
            super.submit(state, poseStack, collector, camera);
            return;
        }
        KiPlane.facing(poseStack, collector, camera.orientation, sink -> new KiFlames(sink).energy(state.trim, 0, 0,
                radius, state.color, state.core, 1, time, state.seed, tailX, tailY, across * speed * 1.5F,
                radius * 7 + 0.4F));
        KiPlane.solidBall(poseStack, collector, camera.orientation, radius * solid(state.trim));
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
