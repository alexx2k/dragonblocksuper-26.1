package com.alex2k.dragonblocksuper.client.flight;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.flight.FlightMode;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/**
 * The sprint flight pose: the whole body tips over to fly head first, following where the player looks. Only the look
 * changes. The hitbox stays as it was.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class FlightClientEvents {
    /** How far into the pose a player is, from 0 to 1, and the pitch the body follows. */
    private record Pose(float lean, float pitch) {
    }

    private static final ContextKey<Pose> POSE =
            new ContextKey<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "flight_pose"));
    // Rotate about the middle of the body, so it stays where the hitbox is.
    private static final float PIVOT_HEIGHT = 0.9F;
    private static final float HEAD_UP_PITCH = -70.0F;
    private static final Map<Avatar, Lean> LEANS = new WeakHashMap<>();

    /** Takes a figure for a menu out of the air. */
    public static void land(AvatarRenderState state) {
        state.setRenderData(POSE, null);
    }

    private FlightClientEvents() {
    }

    /** The local player knows at once. Everyone else is told by the server. */
    public static FlightMode mode(Player player) {
        return player == Minecraft.getInstance().player ? FlightMode.of(player)
                : player.getExistingData(ModAttachments.FLIGHT).orElse(FlightMode.NONE);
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
                    boolean sprinting = mode(player) == FlightMode.SPRINT;
                    float lean = LEANS.computeIfAbsent(player, ignored -> new Lean()).advance(sprinting);
                    if (lean <= 0.0F) {
                        state.setRenderData(POSE, null);
                        return;
                    }
                    float eased = lean * lean * (3.0F - 2.0F * lean);
                    state.setRenderData(POSE, new Pose(eased, state.xRot));
                    // Head lifted to look ahead, arms and legs held still.
                    state.xRot = Mth.lerp(eased, state.xRot, HEAD_UP_PITCH);
                    state.yRot *= 1.0F - eased;
                    state.walkAnimationSpeed *= 1.0F - eased;
                });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void tip(RenderPlayerEvent.Pre<?> event) {
        var state = event.getRenderState();
        Pose pose = state.getRenderData(POSE);
        if (pose != null) {
            event.getPoseStack().pushPose();
            rotate(event.getPoseStack(), state.bodyRot, angle(pose));
        }
    }

    @SubscribeEvent
    public static void restore(RenderPlayerEvent.Post<?> event) {
        if (event.getRenderState().getRenderData(POSE) != null) {
            event.getPoseStack().popPose();
        }
    }

    /** Name tags are drawn inside the tipped pose, so undo it for them. The caller restores the stack. */
    @SubscribeEvent
    public static void uprightName(RenderNameTagEvent.DoRender event) {
        if (event.getEntityRenderState() instanceof AvatarRenderState state) {
            Pose pose = state.getRenderData(POSE);
            if (pose != null) {
                rotate(event.getPoseStack(), state.bodyRot, -angle(pose));
            }
        }
    }

    /** Level flight lies flat. Looking up or down tilts the body with the view. */
    private static float angle(Pose pose) {
        return pose.lean() * (90.0F + pose.pitch());
    }

    private static void rotate(PoseStack poseStack, float bodyRot, float degrees) {
        poseStack.translate(0.0F, PIVOT_HEIGHT, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(-bodyRot));
        poseStack.mulPose(Axis.XP.rotationDegrees(degrees));
        poseStack.mulPose(Axis.YP.rotationDegrees(bodyRot));
        poseStack.translate(0.0F, -PIVOT_HEIGHT, 0.0F);
    }

    private static final class Lean {
        private float value;
        private long last = Util.getMillis();

        private float advance(boolean wanted) {
            long now = Util.getMillis();
            float step = Math.min(0.1F, (now - last) / 1000.0F) * 5.0F;
            last = now;
            value = Mth.clamp(value + (wanted ? step : -step), 0.0F, 1.0F);
            return value;
        }
    }
}
