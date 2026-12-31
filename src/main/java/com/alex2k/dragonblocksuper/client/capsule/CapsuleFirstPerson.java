package com.alex2k.dragonblocksuper.client.capsule;

import com.alex2k.dragonblocksuper.item.storage.CapsuleStorageItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Draws both hands during a press. The capsule moves to the middle. Whatever the other hand holds
 * drops out of view, and that bare arm comes in to press the button.
 */
final class CapsuleFirstPerson {

    /** Where the middle of the capsule ends up, for a right-handed hold: near the middle, below the crosshair. */
    private static final float HELD_X = 0.07F;
    private static final float HELD_Y = -0.155F;
    private static final float HELD_Z = -0.72F;
    /** The models' display transform lifts them this far above the item origin. */
    private static final float MODEL_LIFT = 2.5F / 16;
    /** The model already leans this far; the pose adds the rest of {@link #TILT}. */
    private static final float MODEL_TILT = 8;
    /** How far the button end tips toward the pressing hand, so that arm comes in from the side. */
    private static final float TILT = 70;

    private CapsuleFirstPerson() {
    }

    static void render(RenderHandEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || player.isScoping()) {
            return;
        }

        var frame = CapsulePressAnimation.frame(player, event.getPartialTick());
        if (frame == null) {
            return;
        }

        event.setCanceled(true);
        HumanoidArm arm = event.getHand() == InteractionHand.MAIN_HAND
                ? player.getMainArm()
                : player.getMainArm().getOpposite();
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        PoseStack pose = event.getPoseStack();

        if (event.getHand() == frame.hand()) {
            float raise = frame.raise();
            pose.pushPose();
            pose.translate(side * Mth.lerp(raise, 0.56F, HELD_X),
                    Mth.lerp(raise, -0.52F + MODEL_LIFT, HELD_Y),
                    HELD_Z);
            pose.mulPose(Axis.ZP.rotationDegrees(side * (TILT - MODEL_TILT) * raise));
            pose.translate(0, -MODEL_LIFT, 0);
            draw(event, player, event.getItemStack(), arm);
            pose.popPose();
            return;
        }

        // The other hand: first put its item away, then bring the arm up.
        float lower = Mth.clamp(frame.raise() * 2, 0, 1);
        ItemStack other = event.getItemStack();
        if (!other.isEmpty() && lower < 1) {
            pose.pushPose();
            pose.translate(side * 0.56F, -0.52F - lower * 0.9F, -0.72F);
            draw(event, player, other, arm);
            pose.popPose();
        }

        float enter = Mth.clamp(frame.raise() * 2 - 1, 0, 1);
        if (enter > 0 && !player.isInvisible()) {
            pressingArm(event, player, arm, enter, frame.push(),
                    halfLength(player.getItemInHand(frame.hand())));
        }
    }

    /** Distance from the middle of the capsule to its raised button, at the models' display scale. */
    private static float halfLength(ItemStack stack) {
        float modelHeight = stack.getItem() instanceof CapsuleStorageItem capsule
                ? switch (capsule.size()) {
                    case SMALL -> 10.0F;
                    case MEDIUM -> 11.5F;
                    case LARGE -> 13.0F;
                }
                : 10.0F;
        // Half the model, at 0.6 scale.
        return modelHeight * 0.3F / 16;
    }

    private static void draw(RenderHandEvent event, LocalPlayer player, ItemStack stack, HumanoidArm arm) {
        Minecraft.getInstance().gameRenderer.itemInHandRenderer.renderItem(player, stack,
                arm == HumanoidArm.RIGHT
                        ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                        : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                event.getPoseStack(), event.getSubmitNodeCollector(), event.getPackedLight());
    }

    private static void pressingArm(RenderHandEvent event, LocalPlayer player, HumanoidArm arm,
                                    float enter, float push, float halfLength) {
        // Side of the capsule that the pressing hand comes from.
        int from = arm == HumanoidArm.RIGHT ? 1 : -1;
        // The fist waits just off the button, then drives it down along the capsule's length.
        float reach = halfLength + 0.035F * (1 - push) - 0.018F * push + (1 - enter) * 0.25F;
        float tilt = TILT * Mth.DEG_TO_RAD;
        float x = -from * HELD_X + from * Mth.sin(tilt) * reach;
        float y = HELD_Y + Mth.cos(tilt) * reach;
        Vector3f direction = new Vector3f(-from * 0.86F, -0.08F, -0.42F).normalize();

        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(x, y, HELD_Z);
        pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), direction));
        pose.mulPose(Axis.YP.rotationDegrees(from * 30));
        // Stretched along its length, so the shoulder end stays off screen.
        pose.scale(0.7F, 1.6F, 0.7F);
        // Move the middle of the fist onto that point. Arm parts carry their own shoulder offset.
        pose.translate(from * 6 / 16F, -12 / 16F, 0);

        AvatarRenderer<net.minecraft.client.player.AbstractClientPlayer> renderer =
                Minecraft.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player);
        var skin = player.getSkin().body().texturePath();
        if (arm == HumanoidArm.RIGHT) {
            renderer.renderRightHand(pose, event.getSubmitNodeCollector(), event.getPackedLight(), skin,
                    player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE), player);
        } else {
            renderer.renderLeftHand(pose, event.getSubmitNodeCollector(), event.getPackedLight(), skin,
                    player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE), player);
        }
        pose.popPose();
    }
}
