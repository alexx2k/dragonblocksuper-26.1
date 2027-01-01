package com.alex2k.dragonblocksuper.client.ki;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.guard.ArmBends;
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
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Turns body and shoulders for a {@link ArmFrame}. The elbows are drawn by the same bending arms as the guard.
 * Added to {@link HumanoidModel.ArmPose} through META-INF/enumextensions.json.
 */
public final class CastPose {
    public static final ContextKey<ArmFrame> FRAME =
            new ContextKey<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "cast_frame"));

    /** One arm did not hold anything, so what vanilla did with it is a good place to start from. */
    public static final EnumProxy<HumanoidModel.ArmPose> PROXY = new EnumProxy<>(
            HumanoidModel.ArmPose.class, true, true, (IArmPoseTransformer) CastPose::apply);

    private static final float SHOULDER = 5;
    private static final float SIT_PITCH = -1.45F;
    private static final float SIT_YAW = 0.34F;
    /** Vanilla swings the arms by this much after posing them when sneaking. */
    private static final float SNEAK_ARMS = 0.4F;

    private CastPose() {
    }

    /** The arms for a frame. The body turns by the frame's twist times its amount. */
    public static ArmReach reach(ArmFrame frame, boolean right, float pitch, float yaw) {
        var hands = frame.hands();
        float twist = hands.twist() * frame.amount();
        Vector3f shoulder = shoulder(right, twist);
        Vector3f hand = aim(new Vector3f(right ? hands.right() : hands.left()), frame, pitch, yaw);
        // Measured from the middle of the arm, which hangs a pixel outside its own pivot.
        return ArmReach.to(shoulder, hand, right ? hands.rightElbow() : hands.leftElbow());
    }

    public static Vector3f shoulder(boolean right, float twist) {
        float side = right ? -1 : 1;
        return new Vector3f(side * Mth.cos(twist) * SHOULDER, 2, -side * Mth.sin(twist) * SHOULDER);
    }

    /** Turns a point about the chest to follow the view. */
    public static Vector3f aim(Vector3f point, ArmFrame frame, float pitch, float yaw) {
        float follow = frame.follow();
        if (follow > 0) {
            point.sub(0, 2, 0).rotateX(pitch * follow).rotateY(yaw * follow).add(0, 2, 0);
        }
        return point;
    }

    private static void apply(HumanoidModel<?> model, HumanoidRenderState state, HumanoidArm unused) {
        ArmFrame frame = state.getRenderData(FRAME);
        if (frame == null) {
            return;
        }
        float amount = frame.amount();
        float twist = frame.hands().twist() * amount;
        model.body.yRot += twist;
        var stance = frame.stance();
        if (stance != null) {
            model.head.xRot = Mth.lerp(amount, model.head.xRot, stance.headPitch());
            model.head.yRot *= 1 - amount;
            model.rightLeg.zRot += stance.spread() * amount;
            model.leftLeg.zRot -= stance.spread() * amount;
            if (stance.sit() > 0) {
                float sit = stance.sit() * amount;
                model.rightLeg.xRot = Mth.lerp(sit, model.rightLeg.xRot, SIT_PITCH);
                model.leftLeg.xRot = Mth.lerp(sit, model.leftLeg.xRot, SIT_PITCH);
                model.rightLeg.yRot = Mth.lerp(sit, model.rightLeg.yRot, SIT_YAW);
                model.leftLeg.yRot = Mth.lerp(sit, model.leftLeg.yRot, -SIT_YAW);
            }
        }
        boolean player = model instanceof PlayerModel skin && !skin.rightSleeve.isEmpty();
        float rightBend = pose(model, state, frame, true, twist, amount);
        float leftBend = pose(model, state, frame, false, twist, amount);
        if (player) {
            // The bending arms draw these. Vanilla shows them again before every pose.
            state.setRenderData(ArmBends.KEY, new ArmBends(
                    frame.uses(true) ? rightBend : Float.NaN, frame.uses(false) ? leftBend : Float.NaN));
            model.rightArm.visible = !frame.uses(true);
            model.leftArm.visible = !frame.uses(false);
        }
    }

    private static float pose(HumanoidModel<?> model, HumanoidRenderState state, ArmFrame frame, boolean right,
                              float twist, float amount) {
        ModelPart arm = right ? model.rightArm : model.leftArm;
        // The shoulders are carried round with the body.
        Vector3f shoulder = shoulder(right, twist);
        arm.x = shoulder.x;
        arm.z = shoulder.z;
        if (!frame.uses(right)) {
            arm.yRot += twist;
            return 0;
        }
        ArmReach reach = reach(frame, right, model.head.xRot, model.head.yRot);
        Quaternionf from = new Quaternionf().rotationZYX(arm.zRot, arm.yRot, arm.xRot);
        // Quaternions take the short way round, so an arm never swings through the body or snaps.
        Vector3f turned = from.slerp(reach.shoulder(), amount).getEulerAnglesZYX(new Vector3f());
        arm.setRotation(turned.x - (state.isCrouching ? SNEAK_ARMS * amount : 0), turned.y, turned.z);
        return reach.bend() * amount;
    }
}
