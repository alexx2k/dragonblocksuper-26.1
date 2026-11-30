package com.alex2k.dragonblocksuper.client.renderer;

import com.alex2k.dragonblocksuper.entity.GokuEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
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
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

public final class GokuRenderer extends EntityRenderer<GokuEntity, GokuRenderState> {
    // The OBJ pieces share a foot origin. These are the shoulders in the exported model.
    private static final float SHOULDER_X = 0.3125F;
    private static final float SHOULDER_Y = 1.3828087F;

    private final List<BlockStateModelPart> baseBody;
    private final List<BlockStateModelPart> superSaiyanBody;
    private final List<BlockStateModelPart> leftArm;
    private final List<BlockStateModelPart> rightArm;

    public GokuRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.4F;
        ModelManager models = Minecraft.getInstance().getModelManager();
        BlockStateModelPart body = GokuModelPart.BODY.baked(models);
        this.baseBody = List.of(body, GokuModelPart.BASE_HAIR.baked(models));
        this.superSaiyanBody = List.of(body, GokuModelPart.SUPER_SAIYAN_HAIR.baked(models));
        this.leftArm = List.of(GokuModelPart.LEFT_ARM.baked(models));
        this.rightArm = List.of(GokuModelPart.RIGHT_ARM.baked(models));
    }

    @Override
    public GokuRenderState createRenderState() {
        return new GokuRenderState();
    }

    @Override
    public void extractRenderState(GokuEntity entity, GokuRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.bodyRot = entity.getYRot(partialTick);
        state.scale = entity.getScale();
        state.hasRedOverlay = entity.hurtTime > 0 || entity.deathTime > 0;
        state.deathTime = entity.deathTime > 0 ? entity.deathTime + partialTick : 0;
        state.superSaiyan = entity.isSuperSaiyan();

        float phase = state.ageInTicks + (entity.getId() & 63);
        state.armPitch = Mth.sin(phase * 0.067F) * 0.045F;
        state.armRoll = (1.0F + Mth.cos(phase * 0.083F)) * 0.022F;
    }

    @Override
    public void submit(GokuRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
                       CameraRenderState camera) {
        super.submit(state, poseStack, collector, camera);
        if (state.isInvisible && !state.appearsGlowing()) {
            return;
        }

        RenderType body = Sheets.cutoutBlockSheet();
        RenderType renderType = state.isInvisible ? body.outline().orElseThrow() : body;
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0);
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.bodyRot));
        poseStack.scale(state.scale, state.scale, state.scale);
        if (state.deathTime > 0) {
            float fall = Mth.sqrt((state.deathTime - 1) / 20.0F * 1.6F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(90.0F * Math.min(fall, 1.0F)));
        }
        collector.submitBlockModel(poseStack, renderType, state.superSaiyan ? superSaiyanBody : baseBody,
                BlockModelRenderState.EMPTY_TINTS, state.lightCoords, overlay, state.outlineColor);
        submitArm(leftArm, 1, state, poseStack, collector, renderType, overlay);
        submitArm(rightArm, -1, state, poseStack, collector, renderType, overlay);
        poseStack.popPose();
    }

    private static void submitArm(List<BlockStateModelPart> arm, int side, GokuRenderState state, PoseStack poseStack,
                                  SubmitNodeCollector collector, RenderType renderType, int overlay) {
        poseStack.pushPose();
        Quaternionf rotation = new Quaternionf().rotationXYZ(side * state.armPitch, 0, side * state.armRoll);
        poseStack.rotateAround(rotation, side * SHOULDER_X, SHOULDER_Y, 0);
        collector.submitBlockModel(poseStack, renderType, arm, BlockModelRenderState.EMPTY_TINTS,
                state.lightCoords, overlay, state.outlineColor);
        poseStack.popPose();
    }
}
