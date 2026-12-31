package com.alex2k.dragonblocksuper.client.guard;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

/**
 * Shoulders while blocking: both fists up in front of the face, like a boxer. {@link BentArms} adds the elbows.
 * Added to {@link HumanoidModel.ArmPose} through META-INF/enumextensions.json.
 */
public final class GuardPose {
    static final float SHOULDER_PITCH = -1.0F;
    static final float SHOULDER_INWARD = 0.22F;
    // The left hand leads.
    static final float LEAD_PITCH = -0.2F;

    /** How far the fists are up, from 0 to 1. */
    public static final ContextKey<Float> RAISE =
            new ContextKey<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "guard_pose"));

    /** Set for an arm that was holding something when the guard began to move. */
    static final ContextKey<Boolean> RIGHT_HELD =
            new ContextKey<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "guard_right_held"));
    static final ContextKey<Boolean> LEFT_HELD =
            new ContextKey<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "guard_left_held"));

    public static final EnumProxy<HumanoidModel.ArmPose> PROXY = new EnumProxy<>(
            HumanoidModel.ArmPose.class, true, true, (IArmPoseTransformer) GuardPose::apply);

    private GuardPose() {
    }

    private static void apply(HumanoidModel<?> model, HumanoidRenderState state, HumanoidArm arm) {
        Float raise = state.getRenderData(RAISE);
        if (raise == null) {
            return;
        }
        // Start from how vanilla was holding the arms, so nothing jumps as the guard goes up or down.
        rest(model.rightArm, state.getRenderData(RIGHT_HELD) != null);
        rest(model.leftArm, state.getRenderData(LEFT_HELD) != null);
        // The guard follows the view up and down, within what looks natural, and gives a little with each step.
        float step = Mth.cos(state.walkAnimationPos * 0.6662F) * Math.min(state.walkAnimationSpeed, 1.0F) * 0.07F;
        float pitch = SHOULDER_PITCH + Mth.clamp(model.head.xRot, -0.5F, 0.5F) * 0.5F;
        blend(model.rightArm, raise, pitch + step, model.head.yRot * 0.5F - SHOULDER_INWARD);
        blend(model.leftArm, raise, pitch + LEAD_PITCH - step, model.head.yRot * 0.5F + SHOULDER_INWARD);
        if (model instanceof PlayerModel player && !player.rightSleeve.isEmpty()) {
            // BentArms draws these. Vanilla shows them again before every pose. Armor stops above the elbow, so it
            // stays on the upper arm as it is.
            model.rightArm.visible = false;
            model.leftArm.visible = false;
        }
    }

    private static void rest(ModelPart arm, boolean holding) {
        if (holding) {
            arm.xRot = arm.xRot * 0.5F - (float) (Math.PI / 10);
        }
        arm.yRot = 0;
    }

    private static void blend(ModelPart part, float amount, float xRot, float yRot) {
        part.xRot = Mth.lerp(amount, part.xRot, xRot);
        part.yRot = Mth.lerp(amount, part.yRot, yRot);
        part.zRot = Mth.lerp(amount, part.zRot, 0);
    }
}
