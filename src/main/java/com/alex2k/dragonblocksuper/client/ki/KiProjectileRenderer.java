package com.alex2k.dragonblocksuper.client.ki;

import com.alex2k.dragonblocksuper.client.aura.AuraPainter;
import com.alex2k.dragonblocksuper.entity.ki.KiProjectileEntity;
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
        private Vec3 motion = Vec3.ZERO;
    }

    public KiProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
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
        KiPlane.facing(poseStack, collector, camera.orientation, sink -> new KiFlames(sink).orb(0, 0, radius,
                state.color, state.core, 1, time, state.seed, across < 0.01F ? 0 : x / across,
                across < 0.01F ? 0 : y / across, across * speed * 1.5F));
        KiPlane.solidBall(poseStack, collector, camera.orientation, radius);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
