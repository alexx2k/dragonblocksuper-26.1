package com.alex2k.dragonblocksuper.client.look;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;

/**
 * How wide the parts of a player are drawn for their build. Everything is a factor of the normal player, and 1 for
 * someone average. Lengths never change, so hands, feet and hips stay where every pose expects them.
 */
public record BodyShape(float arm, float chest, float depth, float leg) {
    public static final BodyShape NORMAL = new BodyShape(1, 1, 1, 1);
    private static final float STRONGEST = 1.6F;

    /** @param build 0 for a normal player, -1 for the slimmest and 1 for the strongest. A form can go further */
    public static BodyShape of(float build) {
        float b = Mth.clamp(build, -1, STRONGEST);
        return b == 0 ? NORMAL : b < 0 ? new BodyShape(1 + b * 0.16F, 1 + b * 0.09F, 1 + b * 0.12F, 1 + b * 0.10F)
                : new BodyShape(1 + b * 0.28F, 1 + b * 0.13F, 1 + b * 0.16F, 1 + b * 0.13F);
    }

    static BodyShape of(AvatarRenderState state) {
        var shown = state.getRenderData(PlayerLooks.SHOWN);
        return shown == null ? NORMAL : of(shown.build());
    }

    /** How far the shoulders move out, in pixels, so the arms still hang right beside the chest. */
    private float shoulder() {
        return 4 * (chest - 1) + arm - 1;
    }

    /** Call when the model has its pose. */
    void apply(PlayerModel model) {
        if (equals(NORMAL)) {
            return;
        }
        limb(model.rightArm, arm);
        limb(model.leftArm, arm);
        limb(model.rightLeg, leg);
        limb(model.leftLeg, leg);
        // The shoulders follow a turned chest.
        float out = shoulder();
        float sideways = out * Mth.cos(model.body.yRot);
        float back = out * Mth.sin(model.body.yRot);
        model.rightArm.x -= sideways;
        model.rightArm.z += back;
        model.leftArm.x += sideways;
        model.leftArm.z -= back;
        float hips = 2 * (leg - 1);
        model.rightLeg.x -= hips;
        model.leftLeg.x += hips;
        model.body.xScale *= chest;
        model.body.zScale *= depth;
        // Grows forward only, so capes, wings and long hair still rest on the back.
        float forward = 2 * (depth - 1);
        model.body.x -= forward * Mth.sin(model.body.yRot);
        model.body.z -= forward * Mth.cos(model.body.yRot);
    }

    private static void limb(ModelPart part, float factor) {
        part.xScale *= factor;
        part.zScale *= factor;
    }

    /** For an arm drawn by itself, with the pose at its shoulder and turned. */
    public void scaleArm(PoseStack pose) {
        pose.scale(arm, 1, arm);
    }
}
