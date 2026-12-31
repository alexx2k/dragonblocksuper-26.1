package com.alex2k.dragonblocksuper.client.renderer;

import com.alex2k.dragonblocksuper.entity.SaibamanEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

public final class SaibamanRenderer extends EntityRenderer<SaibamanEntity, SaibamanRenderState> {
    private final Map<SaibamanModelPart, List<BlockStateModelPart>> parts =
            new EnumMap<>(SaibamanModelPart.class);

    public SaibamanRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.24F;
        ModelManager models = Minecraft.getInstance().getModelManager();
        for (SaibamanModelPart part : SaibamanModelPart.values()) {
            parts.put(part, List.of(part.baked(models)));
        }
    }

    @Override
    public SaibamanRenderState createRenderState() {
        return new SaibamanRenderState();
    }

    @Override
    public void extractRenderState(SaibamanEntity entity, SaibamanRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.bodyRot = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        float headRot = Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot);
        state.yRot = Mth.wrapDegrees(headRot - state.bodyRot);
        state.xRot = entity.getXRot(partialTick);
        state.windUp = entity.windUpProgress(partialTick);
        state.scale = entity.getScale();
        state.hasRedOverlay = entity.hurtTime > 0 || entity.deathTime > 0;
        state.deathTime = entity.deathTime > 0 ? entity.deathTime + partialTick : 0;
        state.walkAnimationPos = entity.walkAnimation.position(partialTick);
        state.walkAnimationSpeed = entity.walkAnimation.speed(partialTick);
    }

    /** Pulses brighter and brighter, and stays bright once the aim locks. */
    private static float glow(SaibamanRenderState state) {
        if (state.windUp <= 0) {
            return 0;
        }
        float pulse = state.windUp >= 0.75F ? 1.0F : 0.65F + 0.35F * Mth.sin(state.windUp * Mth.TWO_PI * 4);
        return 0.25F + 0.5F * state.windUp * pulse;
    }

    @Override
    public void submit(SaibamanRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
                       CameraRenderState camera) {
        super.submit(state, poseStack, collector, camera);
        if (state.isInvisible && !state.appearsGlowing()) {
            return;
        }

        RenderType body = Sheets.cutoutBlockSheet();
        RenderType renderType = state.isInvisible ? body.outline().orElseThrow() : body;
        int overlay = LivingEntityRenderer.getOverlayCoords(state, glow(state));
        // Lit from within as the warning builds, so it reads at night too.
        int light = LightCoordsUtil.lightCoordsWithEmission(state.lightCoords, Math.round(state.windUp * 15));
        float stride = Mth.cos(state.walkAnimationPos * 0.6662F) * state.walkAnimationSpeed;

        poseStack.pushPose();
        // The model's face points along negative Z.
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - state.bodyRot));
        poseStack.scale(state.scale, state.scale, state.scale);
        if (state.deathTime > 0) {
            float fall = Mth.sqrt((state.deathTime - 1) / 20.0F * 1.6F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(90.0F * Math.min(fall, 1.0F)));
        }
        for (var entry : parts.entrySet()) {
            SaibamanModelPart part = entry.getKey();
            poseStack.pushPose();
            Quaternionf rotation = part == SaibamanModelPart.HEAD
                    ? new Quaternionf().rotationYXZ(-state.yRot * Mth.DEG_TO_RAD, -state.xRot * Mth.DEG_TO_RAD, 0)
                    : new Quaternionf().rotationX(stride * part.swingDirection);
            poseStack.rotateAround(rotation, part.pivotX, part.pivotY, part.pivotZ);
            collector.submitBlockModel(poseStack, renderType, entry.getValue(),
                    BlockModelRenderState.EMPTY_TINTS, light, overlay, state.outlineColor);
            poseStack.popPose();
        }
        poseStack.popPose();
    }
}
