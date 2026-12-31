package com.alex2k.dragonblocksuper.client.capsule;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

/**
 * Third-person arms for a capsule press: one holds it out, the other comes down on the button.
 * Added to {@link HumanoidModel.ArmPose} through META-INF/enumextensions.json.
 */
public final class CapsulePressPose {

    public static final ContextKey<CapsulePressAnimation.Frame> FRAME = new ContextKey<>(
            Identifier.fromNamespaceAndPath("dragonblocksuper", "capsule_press"));

    public static final EnumProxy<HumanoidModel.ArmPose> PROXY = new EnumProxy<>(
            HumanoidModel.ArmPose.class,
            true,
            true,
            (IArmPoseTransformer) CapsulePressPose::apply);

    private CapsulePressPose() {
    }

    /** {@code arm} is the one holding the capsule. */
    private static void apply(HumanoidModel<?> model, HumanoidRenderState state, HumanoidArm arm) {
        CapsulePressAnimation.Frame frame = state.getRenderData(FRAME);
        if (frame == null) {
            return;
        }

        boolean right = arm == HumanoidArm.RIGHT;
        float inward = right ? -1 : 1;
        ModelPart holding = right ? model.rightArm : model.leftArm;
        ModelPart pressing = right ? model.leftArm : model.rightArm;

        blend(holding, frame.raise(), -0.85F, inward * 0.45F);
        // Lifted above the capsule, then down onto it.
        blend(pressing, frame.raise(), Mth.lerp(frame.push(), -1.55F, -1.15F), -inward * 0.65F);
    }

    private static void blend(ModelPart part, float amount, float xRot, float yRot) {
        part.xRot = Mth.lerp(amount, part.xRot, xRot);
        part.yRot = Mth.lerp(amount, part.yRot, yRot);
        part.zRot = Mth.lerp(amount, part.zRot, 0);
    }
}
