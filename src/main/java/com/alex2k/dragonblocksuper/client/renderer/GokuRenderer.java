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
    // The OBJ pieces share a foot origin. These are the joints in the exported model.
    private static final float SHOULDER_X = 0.3125F;
    private static final float SHOULDER_Y = 1.3828087F;
    private static final float HIP_X = 0.1275F;
    private static final float HIP_Y = 0.758F;
    private static final float NECK_Y = 1.508F;
    private static final float MAX_HEAD_YAW = 75.0F;

    private final List<BlockStateModelPart> baseHead;
    private final List<BlockStateModelPart> superSaiyanHead;
    private final List<BlockStateModelPart> torso;
    private final List<BlockStateModelPart> leftArm;
    private final List<BlockStateModelPart> rightArm;
    private final List<BlockStateModelPart> leftLeg;
    private final List<BlockStateModelPart> rightLeg;

    public GokuRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.4F;
        ModelManager models = Minecraft.getInstance().getModelManager();
        BlockStateModelPart head = GokuModelPart.HEAD.baked(models);
        this.baseHead = List.of(head, GokuModelPart.BASE_HAIR.baked(models));
        this.superSaiyanHead = List.of(head, GokuModelPart.SUPER_SAIYAN_HAIR.baked(models));
        this.torso = List.of(GokuModelPart.TORSO.baked(models));
        this.leftArm = List.of(GokuModelPart.LEFT_ARM.baked(models));
        this.rightArm = List.of(GokuModelPart.RIGHT_ARM.baked(models));
        this.leftLeg = List.of(GokuModelPart.LEFT_LEG.baked(models));
        this.rightLeg = List.of(GokuModelPart.RIGHT_LEG.baked(models));
    }

    @Override
    public GokuRenderState createRenderState() {
        return new GokuRenderState();
    }

    @Override
    public void extractRenderState(GokuEntity entity, GokuRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.bodyRot = entity.getYRot(partialTick);
        float headRot = Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot);
        state.yRot = Mth.clamp(Mth.wrapDegrees(headRot - state.bodyRot), -MAX_HEAD_YAW, MAX_HEAD_YAW);
        state.xRot = entity.getXRot(partialTick);
        state.scale = entity.getScale();
        state.hasRedOverlay = entity.hurtTime > 0 || entity.deathTime > 0;
        state.deathTime = entity.deathTime > 0 ? entity.deathTime + partialTick : 0;
        state.superSaiyan = entity.isSuperSaiyan();

        float phase = state.ageInTicks + (entity.getId() & 63);
        state.armPitch = Mth.sin(phase * 0.067F) * 0.045F;
        state.armRoll = (1.0F + Mth.cos(phase * 0.083F)) * 0.022F;
        state.stride = Mth.cos(entity.walkAnimation.position(partialTick) * 0.6662F)
                * entity.walkAnimation.speed(partialTick);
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
        submitPart(torso, new Quaternionf(), 0, 0, state, poseStack, collector, renderType, overlay);
        // The model's face points along positive Z.
        Quaternionf look = new Quaternionf().rotationYXZ(
                -state.yRot * Mth.DEG_TO_RAD, state.xRot * Mth.DEG_TO_RAD, 0);
        submitPart(state.superSaiyan ? superSaiyanHead : baseHead, look, 0, NECK_Y,
                state, poseStack, collector, renderType, overlay);
        for (int side = -1; side <= 1; side += 2) {
            Quaternionf arm = new Quaternionf().rotationXYZ(
                    side * (state.armPitch - state.stride * 0.8F), 0, side * state.armRoll);
            submitPart(side > 0 ? leftArm : rightArm, arm, side * SHOULDER_X, SHOULDER_Y,
                    state, poseStack, collector, renderType, overlay);
            Quaternionf leg = new Quaternionf().rotationX(side * state.stride);
            submitPart(side > 0 ? leftLeg : rightLeg, leg, side * HIP_X, HIP_Y,
                    state, poseStack, collector, renderType, overlay);
        }
        poseStack.popPose();
    }

    private static void submitPart(List<BlockStateModelPart> part, Quaternionf rotation, float pivotX, float pivotY,
                                   GokuRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
                                   RenderType renderType, int overlay) {
        poseStack.pushPose();
        poseStack.rotateAround(rotation, pivotX, pivotY, 0);
        collector.submitBlockModel(poseStack, renderType, part, BlockModelRenderState.EMPTY_TINTS,
                state.lightCoords, overlay, state.outlineColor);
        poseStack.popPose();
    }
}
