package com.alex2k.dragonblocksuper.client.pole;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.guard.BentArms;
import com.alex2k.dragonblocksuper.client.ki.ArmReach;
import com.alex2k.dragonblocksuper.client.ki.CastPose;
import com.alex2k.dragonblocksuper.client.look.PlayerLooks;
import com.alex2k.dragonblocksuper.item.ModItems;
import com.alex2k.dragonblocksuper.player.pole.PoleState;
import com.alex2k.dragonblocksuper.player.pole.PoleState.Use;
import com.alex2k.dragonblocksuper.player.pole.PowerPole;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Follows how every player handles a Power Pole, and draws the local one from inside. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class PoleArms {
    /** Player models are drawn this much smaller than a block's sixteen pixels. */
    private static final float PIXEL = 0.9375F / 16;
    private static final float FIRST_PERSON_Y = -0.40F;
    private static final float FIRST_PERSON_Z = -0.34F;
    private static final Map<Player, Track> TRACKS = new WeakHashMap<>();

    private PoleArms() {
    }

    /** Eases between what the server says and what is drawn. */
    private static final class Track {
        private PoleState shown = PoleState.NONE;
        private float since;
        private float last;
        private float amount;
        private float pulled;
        private float planted;

        private void advance(Player player, float partialTick) {
            float now = player.tickCount + partialTick;
            float step = Mth.clamp(now - last, 0, 5);
            last = now;
            PoleState state = PowerPole.state(player);
            boolean using = isWinding(player);
            boolean out = state.use() != Use.NONE;
            if (out && state.serial() != shown.serial()) {
                since = now;
            }
            if (out) {
                shown = state;
            } else if (using) {
                shown = PoleState.NONE;
            }
            amount = Mth.clamp(amount + (using || out ? step : -step) / 4, 0, 1);
            if (!holds(player)) {
                amount = 0;
            }
            float wound = using ? PowerPole.charge(player.getTicksUsingItem() + partialTick) : 0;
            pulled += (wound - pulled) * Math.min(1, step * 0.6F);
            boolean standing = out && state.use() == Use.VAULT
                    || using && player.getXRot() >= PowerPole.VAULT_PITCH;
            planted = Mth.clamp(planted + (standing ? step : -step) / 4, 0, 1);
        }

        private float grown(float now) {
            return shown.use() == Use.NONE ? 0 : shown.grown(now - since);
        }
    }

    private static boolean holds(Player player) {
        return player.getMainHandItem().is(ModItems.POWER_POLE);
    }

    private static boolean isWinding(Player player) {
        return player.isUsingItem() && player.getUseItem().is(ModItems.POWER_POLE);
    }

    private static Track track(Player player, float partialTick) {
        var track = TRACKS.computeIfAbsent(player, ignored -> new Track());
        track.advance(player, partialTick);
        return track;
    }

    private static float ease(float t) {
        return t * t * (3 - 2 * t);
    }

    private static boolean isRight(Player player) {
        return player.getMainArm() == HumanoidArm.RIGHT;
    }

    /** What the body does with a pole right now, or null. Also takes the pole out of the hands of vanilla. */
    public static @Nullable PoleFrame wear(Player player, AvatarRenderState state) {
        state.setRenderData(PoleLayer.HELD, null);
        if (!holds(player)) {
            return null;
        }
        var track = track(player, state.partialTick);
        float now = player.tickCount + state.partialTick;
        float grown = track.grown(now);
        boolean right = isRight(player);
        boolean vault = track.shown.use() == Use.VAULT;
        float pixel = PIXEL * player.getScale();
        Vector3f foot = null;
        Vector3f way = PoleFrame.DOWN;
        if (vault && track.planted > 0) {
            Vec3 away = track.shown.base().subtract(player.getPosition(state.partialTick));
            Vec3 forward = Vec3.directionFromRotation(0, state.bodyRot);
            Vec3 toLeft = Vec3.directionFromRotation(0, state.bodyRot - 90);
            // The model has x to the left, y down from the neck and z backward.
            foot = new Vector3f((float) away.dot(toLeft) / pixel, 24 - (float) away.y / pixel, (float) -away.dot(forward) / pixel);
            way = new Vector3f(foot).sub(0, 5, -7.3F).normalize();
            // Sliding back up into the hands.
            foot.sub(0, 5, -7.3F).mul(Math.max(0.12F, now - track.since < PoleState.GROW_TICKS ? 1 : grown)).add(0, 5, -7.3F);
        }
        var frame = track.amount <= 0 ? null : new PoleFrame(ease(track.amount), ease(track.pulled),
                track.shown.use() == Use.THRUST ? grown : 0, ease(track.planted), way, !right, false, now);
        float reach = track.shown.use() == Use.THRUST ? track.shown.length() * grown / pixel - 5 : 0;
        state.setRenderData(PoleLayer.HELD, new PoleLayer.Held(frame, right, reach, foot));
        (right ? state.rightHandItemState : state.leftHandItemState).clear();
        return frame;
    }

    /** A figure in a menu holds nothing. */
    public static void drop(AvatarRenderState state) {
        state.setRenderData(PoleLayer.HELD, null);
    }

    @SubscribeEvent
    public static void renderHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isScoping() || !holds(player)) {
            return;
        }
        float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var track = track(player, partialTick);
        if (track.amount <= 0) {
            return;
        }
        event.setCanceled(true);
        if (player.isInvisible()) {
            return;
        }
        boolean main = event.getHand() == InteractionHand.MAIN_HAND;
        boolean right = main == isRight(player);
        int side = right ? 1 : -1;
        var pose = event.getPoseStack();
        float amount = ease(track.amount);
        // First what is held drops out of view, then both hands bring the pole up. The same backward.
        float lower = Math.min(1, amount * 2);
        if (lower < 1) {
            if (!event.getItemStack().isEmpty()) {
                pose.pushPose();
                pose.translate(side * 0.56F, -0.52F - lower * 0.8F, -0.72F);
                Minecraft.getInstance().gameRenderer.itemInHandRenderer.renderItem(player, event.getItemStack(),
                        right ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                        pose, event.getSubmitNodeCollector(), event.getPackedLight());
                pose.popPose();
            }
            return;
        }
        float now = player.tickCount + partialTick;
        float grown = track.grown(now);
        boolean vault = track.shown.use() == Use.VAULT;
        // The hands are locked to the view here, and only the pole itself turns to its foot.
        var frame = new PoleFrame(1, ease(track.pulled), track.shown.use() == Use.THRUST ? grown : 0, 0, PoleFrame.DOWN,
                !isRight(player), true, now);
        ArmReach reach = CastPose.reach(frame, right, 0, 0);
        Vector3f shoulder = CastPose.shoulder(right, frame.hands().twist());
        pose.pushPose();
        pose.translate(0, FIRST_PERSON_Y - (2 - amount * 2) * 0.7F, FIRST_PERSON_Z);
        // Player models are upside down and mirrored.
        pose.scale(-1, -1, 1);
        if (main) {
            Vector3f hand = new Vector3f(right ? frame.hands().right() : frame.hands().left());
            Vector3f way = new Vector3f(0, 0, -1);
            float front = PoleLayer.LENGTH - 2;
            if (vault && track.planted > 0) {
                Vec3 away = track.shown.base().subtract(player.getEyePosition(partialTick));
                Vector3f seen = away.toVector3f().rotate(new Quaternionf().rotationYXZ(
                        (180 - player.getViewYRot(partialTick)) * Mth.DEG_TO_RAD,
                        -player.getViewXRot(partialTick) * Mth.DEG_TO_RAD, 0).conjugate());
                Vector3f foot = new Vector3f(-seen.x * 16, -(seen.y - FIRST_PERSON_Y) * 16, (seen.z - FIRST_PERSON_Z) * 16)
                        .sub(hand);
                front = Math.max(front * (1 - ease(track.planted)),
                        foot.length() * (now - track.since < PoleState.GROW_TICKS ? 1 : grown));
                PoleLayer.turnTo(way, foot.normalize(), ease(track.planted));
            } else if (track.shown.use() == Use.THRUST) {
                front = Math.max(front, track.shown.length() * grown * 16 - 5);
            }
            PoleLayer.draw(pose, event.getSubmitNodeCollector(), event.getPackedLight(), hand, way, 1.6F, front);
        }
        pose.translate(shoulder.x / 16, shoulder.y / 16, shoulder.z / 16);
        pose.mulPose(new Quaternionf(reach.shoulder()));
        PlayerLooks.shape(player).scaleArm(pose);
        var skin = PlayerLooks.skin(player);
        BentArms.draw(pose, event.getSubmitNodeCollector(), RenderTypes.entityTranslucent(skin.body().texturePath()),
                event.getPackedLight(), OverlayTexture.NO_OVERLAY, right, skin.model() == PlayerModelType.SLIM, true,
                reach.bend(), 0);
        pose.popPose();
    }
}
