package com.alex2k.dragonblocksuper.client.ki;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.aura.AuraMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Consumer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

/** Puts flat flame shapes into the world. */
final class KiPlane {
    /**
     * Position and colour only, so flames are not shaded like a solid surface. As vanilla's debug quads, but those are
     * sorted by distance, which would shuffle layers lying in the same plane.
     */
    static final RenderType FLAMES = RenderType.create(DragonBlockSuper.MODID + ":ki_flames",
            RenderSetup.builder(RenderPipelines.DEBUG_QUADS).createRenderSetup());

    /** After the see-through parts of creatures, so those cannot be painted over a flame in front of them. */
    static final int ORDER = 5;

    private KiPlane() {
    }

    /** On a plane facing the camera, around the current origin. */
    static void facing(PoseStack poseStack, SubmitNodeCollector collector, Quaternionfc camera,
                       Consumer<AuraMesh.Sink> drawing) {
        on(poseStack, collector, new Vector3f(1, 0, 0).rotate(camera), new Vector3f(0, 1, 0).rotate(camera), drawing);
    }

    /** On the plane of two directions. */
    static void on(PoseStack poseStack, SubmitNodeCollector collector, Vector3f x, Vector3f y,
                   Consumer<AuraMesh.Sink> drawing) {
        collector.order(ORDER).submitCustomGeometry(poseStack, FLAMES, (pose, buffer) ->
                drawing.accept((px, py, depth, argb) -> buffer.addVertex(pose, x.x * px + y.x * py,
                        x.y * px + y.y * py, x.z * px + y.z * py).setColor(argb)));
    }

    /**
     * Marks the bright middle of a ball as solid. Flames leave no depth, and the game draws glass, water and clouds
     * later, so without this the ones behind would show through.
     */
    static void solidBall(PoseStack poseStack, SubmitNodeCollector collector, Quaternionfc camera, float radius) {
        var x = new Vector3f(1, 0, 0).rotate(camera).mul(radius);
        var y = new Vector3f(0, 1, 0).rotate(camera).mul(radius);
        solid(poseStack, collector, x, y, sink -> {
            for (int i = 0; i < 20; i += 2) {
                float a = (float) Math.PI * i / 10;
                float b = (float) Math.PI * (i + 1) / 10;
                float c = (float) Math.PI * (i + 2) / 10;
                sink.quad(0, 0, Mth.cos(a), Mth.sin(a), Mth.cos(b), Mth.sin(b), Mth.cos(c), Mth.sin(c));
            }
        });
    }

    /** The same for a beam along the first direction. */
    static void solidBeam(PoseStack poseStack, SubmitNodeCollector collector, Vector3f x, Vector3f y, float length,
                          float width) {
        solid(poseStack, collector, x, y, sink -> {
            // It opens up over the first blocks, as the flames do.
            float open = Math.min(length, KiFlames.BEAM_OPENS);
            float near = width * KiFlames.opening(0);
            float far = width * KiFlames.opening(open);
            sink.quad(0, -near, open, -far, open, far, 0, near);
            sink.quad(open, -far, length, -far, length, far, open, far);
        });
    }

    private static void solid(PoseStack poseStack, SubmitNodeCollector collector, Vector3f x, Vector3f y,
                              Consumer<Quads> drawing) {
        collector.order(ORDER + 1).submitCustomGeometry(poseStack, RenderTypes.waterMask(), (pose, buffer) ->
                drawing.accept((x1, y1, x2, y2, x3, y3, x4, y4) -> {
                    float[] corners = {x1, y1, x2, y2, x3, y3, x4, y4};
                    // Both ways round, since this type leaves out the backs.
                    for (int i = 0; i < 8; i++) {
                        int at = 2 * (i < 4 ? i : 7 - i);
                        float px = corners[at];
                        float py = corners[at + 1];
                        buffer.addVertex(pose, x.x * px + y.x * py, x.y * px + y.y * py, x.z * px + y.z * py);
                    }
                }));
    }

    @FunctionalInterface
    private interface Quads {
        void quad(float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4);
    }
}
