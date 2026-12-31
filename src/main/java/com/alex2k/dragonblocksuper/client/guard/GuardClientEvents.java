package com.alex2k.dragonblocksuper.client.guard;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.input.ModKeyMappings;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.guard.Guard;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.joml.Quaternionf;

/** What blocking looks like and which controls it holds back. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class GuardClientEvents {
    private static final float SHOULDER_X = 5;
    private static final float FIRST_PERSON_Y = -0.36F;
    private static final float FIRST_PERSON_Z = -0.45F;
    private static final Map<Player, Raise> RAISES = new WeakHashMap<>();

    private GuardClientEvents() {
    }

    /** Block shares F with hand swapping. Once learned it wins, before vanilla looks at the key this tick. */
    @SubscribeEvent
    public static void claimSharedKey(ClientTickEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        var swap = minecraft.options.keySwapOffhand;
        if (minecraft.player != null && ModKeyMappings.BLOCK.same(swap)
                && Abilities.has(minecraft.player, Abilities.BLOCK)) {
            while (swap.consumeClick()) {
                // Dropped on purpose.
            }
        }
    }

    @SubscribeEvent
    public static void holdHands(InputEvent.InteractionKeyMappingTriggered event) {
        var player = Minecraft.getInstance().player;
        if (player != null && !event.isPickBlock() && Guard.isUp(player)) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void noSprint(MovementInputUpdateEvent event) {
        if (event.getEntity() instanceof LocalPlayer player && Guard.isUp(player)) {
            Input keys = event.getInput().keyPresses;
            event.getInput().keyPresses = new Input(keys.forward(), keys.backward(), keys.left(), keys.right(),
                    keys.jump(), keys.shift(), false);
            player.setSprinting(false);
        }
    }

    private static float raise(Player player) {
        float value = RAISES.computeIfAbsent(player, ignored -> new Raise()).advance(Guard.isUp(player));
        return value * value * (3.0F - 2.0F * value);
    }

    @SubscribeEvent
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void renderState(RegisterRenderStateModifiersEvent event) {
        // Passed raw: the typed form rejects AvatarRenderer's two-part entity bound at startup.
        event.registerEntityModifier(
                (Class) AvatarRenderer.class,
                (Entity entity, EntityRenderState renderState) -> {
                    if (!(entity instanceof Player player) || !(renderState instanceof AvatarRenderState state)) {
                        return;
                    }
                    float raise = raise(player);
                    state.setRenderData(GuardPose.RAISE, raise > 0 ? raise : null);
                    if (raise > 0) {
                        state.setRenderData(GuardPose.RIGHT_HELD,
                                state.rightArmPose == HumanoidModel.ArmPose.ITEM ? true : null);
                        state.setRenderData(GuardPose.LEFT_HELD,
                                state.leftArmPose == HumanoidModel.ArmPose.ITEM ? true : null);
                        // Both hands are fists, so nothing is held.
                        state.rightHandItemState.clear();
                        state.leftHandItemState.clear();
                        state.rightArmPose = GuardPose.PROXY.getValue();
                        state.leftArmPose = GuardPose.PROXY.getValue();
                    }
                });
    }

    /** First person: put away whatever is held and bring both fists up. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void renderHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isScoping()) {
            return;
        }
        float raise = raise(player);
        if (raise <= 0) {
            return;
        }
        event.setCanceled(true);
        if (player.isInvisible()) {
            return;
        }
        HumanoidArm arm = event.getHand() == InteractionHand.MAIN_HAND
                ? player.getMainArm() : player.getMainArm().getOpposite();
        boolean right = arm == HumanoidArm.RIGHT;
        int side = right ? 1 : -1;
        var pose = event.getPoseStack();
        // First what was held drops out of view, then the fists come up. The same backward.
        float lower = Mth.clamp(raise * 2, 0, 1);
        if (lower < 1) {
            var held = event.getItemStack();
            if (!held.isEmpty()) {
                pose.pushPose();
                pose.translate(side * 0.56F, -0.52F - lower * 0.8F, -0.72F);
                Minecraft.getInstance().gameRenderer.itemInHandRenderer.renderItem(player, held,
                        right ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                        pose, event.getSubmitNodeCollector(), event.getPackedLight());
                pose.popPose();
            }
            return;
        }
        float enter = Mth.clamp(raise * 2 - 1, 0, 1);
        pose.pushPose();
        // The same guard as in third person, held a little lower and further out so the view stays clear.
        pose.translate(0, FIRST_PERSON_Y - (1 - enter) * 0.7F, FIRST_PERSON_Z);
        // Player models are upside down and mirrored.
        pose.scale(-1, -1, 1);
        pose.translate(side * -SHOULDER_X / 16, 0, 0);
        pose.mulPose(new Quaternionf().rotationZYX(0, -side * GuardPose.SHOULDER_INWARD,
                GuardPose.SHOULDER_PITCH + (right ? 0 : GuardPose.LEAD_PITCH)));
        var skin = player.getSkin();
        BentArms.draw(pose, event.getSubmitNodeCollector(),
                RenderTypes.entityTranslucent(skin.body().texturePath()), event.getPackedLight(),
                OverlayTexture.NO_OVERLAY, right, skin.model() == PlayerModelType.SLIM,
                player.isModelPartShown(right ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE),
                BentArms.guardBend(right, 1), 1);
        pose.popPose();
    }

    /** Eases the fists up in under a fifth of a second. */
    private static final class Raise {
        private float value;
        private long last = Util.getMillis();

        private float advance(boolean wanted) {
            long now = Util.getMillis();
            float step = Math.min(0.1F, (now - last) / 1000.0F) * 5.5F;
            last = now;
            value = Mth.clamp(value + (wanted ? step : -step), 0.0F, 1.0F);
            return value;
        }
    }
}
