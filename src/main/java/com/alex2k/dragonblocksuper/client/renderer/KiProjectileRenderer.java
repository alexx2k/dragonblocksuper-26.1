package com.alex2k.dragonblocksuper.client.renderer;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.entity.ki.KiProjectileEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

public class KiProjectileRenderer
        extends EntityRenderer<KiProjectileEntity, KiProjectileRenderState> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(
                    DragonBlockSuper.MODID,
                    "textures/projectile/ki_projectile.png"
            );

    private static final RenderType RENDER_TYPE =
            RenderTypes.entityTranslucentEmissive(TEXTURE);

    private static final int FULL_BRIGHT = 0xF000F0;

    public KiProjectileRenderer(
            EntityRendererProvider.Context context
    ) {
        super(context);
    }

    @Override
    public KiProjectileRenderState createRenderState() {
        return new KiProjectileRenderState();
    }

    @Override
    public void extractRenderState(
            KiProjectileEntity entity,
            KiProjectileRenderState state,
            float partialTick
    ) {
        super.extractRenderState(entity, state, partialTick);
        state.colour = entity.getColour();
    }

    @Override
    public void submit(
            KiProjectileRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            CameraRenderState camera
    ) {
        float pulse = Mth.sin(state.ageInTicks * 0.35F) * 0.008F;

        float coreHalfSize = 0.125F;
        float auraHalfSize = 0.165F + pulse;

        float red = ((state.colour >> 16) & 255) / 255.0F;
        float green = ((state.colour >> 8) & 255) / 255.0F;
        float blue = (state.colour & 255) / 255.0F;

        collector.submitCustomGeometry(
                poseStack,
                RENDER_TYPE,
                (pose, consumer) -> {
                    emitCube(
                            pose,
                            consumer,
                            auraHalfSize,
                            red,
                            green,
                            blue,
                            0.35F
                    );

                    emitCube(
                            pose,
                            consumer,
                            auraHalfSize + 0.04F,
                            red,
                            green,
                            blue,
                            0.14F
                    );

                    emitCube(
                            pose,
                            consumer,
                            auraHalfSize + 0.08F,
                            red,
                            green,
                            blue,
                            0.06F
                    );
                }
        );

        super.submit(state, poseStack, collector, camera);
    }

    private static void emitCube(
            PoseStack.Pose pose,
            VertexConsumer consumer,
            float size,
            float red,
            float green,
            float blue,
            float alpha
    ) {
        // Front
        quad(
                pose, consumer,
                -size, -size, size,
                size, -size, size,
                size, size, size,
                -size, size, size,
                red, green, blue, alpha,
                0, 0, 1
        );

        // Back
        quad(
                pose, consumer,
                size, -size, -size,
                -size, -size, -size,
                -size, size, -size,
                size, size, -size,
                red, green, blue, alpha,
                0, 0, -1
        );

        // Left
        quad(
                pose, consumer,
                -size, -size, -size,
                -size, -size, size,
                -size, size, size,
                -size, size, -size,
                red, green, blue, alpha,
                -1, 0, 0
        );

        // Right
        quad(
                pose, consumer,
                size, -size, size,
                size, -size, -size,
                size, size, -size,
                size, size, size,
                red, green, blue, alpha,
                1, 0, 0
        );

        // Top
        quad(
                pose, consumer,
                -size, size, size,
                size, size, size,
                size, size, -size,
                -size, size, -size,
                red, green, blue, alpha,
                0, 1, 0
        );

        // Bottom
        quad(
                pose, consumer,
                -size, -size, -size,
                size, -size, -size,
                size, -size, size,
                -size, -size, size,
                red, green, blue, alpha,
                0, -1, 0
        );
    }

    private static void quad(
            PoseStack.Pose pose,
            VertexConsumer consumer,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float x4, float y4, float z4,
            float red,
            float green,
            float blue,
            float alpha,
            float normalX,
            float normalY,
            float normalZ
    ) {
        vertex(pose, consumer, x1, y1, z1, 0, 1,
                red, green, blue, alpha, normalX, normalY, normalZ);

        vertex(pose, consumer, x2, y2, z2, 1, 1,
                red, green, blue, alpha, normalX, normalY, normalZ);

        vertex(pose, consumer, x3, y3, z3, 1, 0,
                red, green, blue, alpha, normalX, normalY, normalZ);

        vertex(pose, consumer, x4, y4, z4, 0, 0,
                red, green, blue, alpha, normalX, normalY, normalZ);
    }

    private static void vertex(
            PoseStack.Pose pose,
            VertexConsumer consumer,
            float x,
            float y,
            float z,
            float u,
            float v,
            float red,
            float green,
            float blue,
            float alpha,
            float normalX,
            float normalY,
            float normalZ
    ) {
        consumer.addVertex(pose.pose(), x, y, z)
                .setColor(red, green, blue, alpha)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(FULL_BRIGHT)
                .setNormal(pose, normalX, normalY, normalZ);
    }
}