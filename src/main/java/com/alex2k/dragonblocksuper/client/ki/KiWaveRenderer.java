package com.alex2k.dragonblocksuper.client.ki;

import com.alex2k.dragonblocksuper.client.aura.AuraPainter;
import com.alex2k.dragonblocksuper.entity.ki.KiWaveEntity;
import com.alex2k.dragonblocksuper.move.MoveTrim;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** A beam, turned about its own length so its flat side always faces the camera. */
public final class KiWaveRenderer extends EntityRenderer<KiWaveEntity, KiWaveRenderer.State> {
    private static final MoveTrim STAR = MoveTrim.CLASSIC.with(MoveTrim.Form.STAR);

    public static final class State extends EntityRenderState {
        private int color;
        private int core;
        private int seed;
        private float width;
        private float length;
        private float strength;
        private MoveTrim trim = MoveTrim.CLASSIC;
        private Vec3 look = Vec3.ZERO;
        private Vec3 start = Vec3.ZERO;
        /** Colour of the wave it pushes against, or -1. Only one of the two draws where they meet. */
        private int met = -1;
    }

    public KiWaveRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(KiWaveEntity entity) {
        return entity.getBoundingBox().expandTowards(entity.getLookAngle().scale(entity.getLength() + 1)).inflate(2);
    }

    @Override
    public void extractRenderState(KiWaveEntity entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.color = entity.getColour();
        state.core = entity.getCore();
        state.seed = entity.getId();
        state.trim = entity.trim();
        state.strength = entity.strength(partialTick);
        state.length = entity.getLength(partialTick);
        // Thins out as it ends, rather than only fading.
        state.width = entity.getWidth() * (0.35F + 0.65F * state.strength);
        var met = entity.met();
        state.met = met == null || met.getId() < entity.getId() ? -1 : met.getColour();
        state.look = Vec3.directionFromRotation(Mth.lerp(partialTick, entity.xRotO, entity.getXRot()),
                Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot()));
        // Stay in the hands as they are drawn this frame. The entity itself is always a moment behind.
        var shooter = entity.shooter();
        state.start = shooter == null ? new Vec3(state.x, state.y, state.z)
                : KiWaveEntity.hands(shooter.getEyePosition(partialTick), state.look);
    }

    /** Both energies pressed into one trembling ball, with light bursting out of it. */
    private static void clash(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera,
                              Vector3f way, float time) {
        float tremble = 1 + 0.12F * Mth.sin(time * 31) + 0.07F * Mth.sin(time * 53);
        float radius = (0.55F + state.width * 1.5F) * tremble;
        poseStack.pushPose();
        poseStack.translate(way.x * state.length, way.y * state.length, way.z * state.length);
        KiPlane.facing(poseStack, collector, camera.orientation, sink -> {
            var flames = new KiFlames(sink);
            flames.orb(0, 0, radius * 1.25F, state.met, state.core, 0.75F, time * 1.4F, state.seed + 31, 0, 0, 0);
            flames.energy(STAR, 0, 0, radius * 0.95F, state.color, state.core, 0.8F, time * 1.7F, state.seed, 0, 0, 0, 0);
            flames.glow(0, 0, radius * 0.95F, 0xFFFFFF, 1);
        });
        KiPlane.solidBall(poseStack, collector, camera.orientation, radius);
        poseStack.popPose();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.strength <= 0) {
            return;
        }
        Vec3 toCamera = camera.pos.subtract(state.start);
        Vec3 side = state.look.cross(toCamera);
        // Looking straight down it there is no better side than any other.
        side = side.lengthSqr() < 1.0E-5 ? new Vec3(new Vector3f(1, 0, 0).rotate(camera.orientation)) : side.normalize();
        Vector3f x = state.look.toVector3f();
        Vector3f y = side.toVector3f();
        float time = AuraPainter.seconds();
        poseStack.pushPose();
        poseStack.translate(state.start.x - state.x, state.start.y - state.y, state.start.z - state.z);
        KiPlane.on(poseStack, collector, x, y, sink -> new KiFlames(sink).beam(state.trim, state.length, state.width,
                state.color, state.core, state.strength, time, state.seed));
        // Both ends are round from any side, so looking along the beam still shows something.
        KiPlane.facing(poseStack, collector, camera.orientation, sink -> new KiFlames(sink).orb(0, 0,
                state.width * 0.55F, state.color, state.core, state.strength, time, state.seed + 5, 0, 0, 0));
        if (state.strength > 0.8F) {
            KiPlane.solidBall(poseStack, collector, camera.orientation, state.width * 0.55F);
            KiPlane.solidBeam(poseStack, collector, x, y, state.length, state.width * 0.9F);
            poseStack.pushPose();
            poseStack.translate(x.x * state.length, x.y * state.length, x.z * state.length);
            KiPlane.solidBall(poseStack, collector, camera.orientation, state.width * 1.6F * KiProjectileRenderer.solid(state.trim));
            poseStack.popPose();
        }
        if (state.met >= 0) {
            clash(state, poseStack, collector, camera, x, time);
        }
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
