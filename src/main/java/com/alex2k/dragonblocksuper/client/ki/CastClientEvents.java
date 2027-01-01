package com.alex2k.dragonblocksuper.client.ki;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.aura.AuraMesh;
import com.alex2k.dragonblocksuper.client.aura.AuraPainter;
import com.alex2k.dragonblocksuper.client.form.AwakeningScene;
import com.alex2k.dragonblocksuper.client.guard.ArmBends;
import com.alex2k.dragonblocksuper.client.guard.BentArms;
import com.alex2k.dragonblocksuper.client.look.PlayerLooks;
import com.alex2k.dragonblocksuper.client.mind.Meditation;
import com.alex2k.dragonblocksuper.client.pole.PoleArms;
import com.alex2k.dragonblocksuper.move.KiAttacks;
import com.alex2k.dragonblocksuper.move.MoveCast;
import com.alex2k.dragonblocksuper.move.MoveCasting;
import com.alex2k.dragonblocksuper.move.MoveStyle;
import com.alex2k.dragonblocksuper.player.guard.Guard;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** What using a move looks like on the fighter, in both views, and which controls it holds back. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class CastClientEvents {
    private static final double MAX_DISTANCE = 96;
    /** Player models are drawn this much smaller than a block's sixteen pixels. */
    private static final float MODEL_SCALE = 0.9375F / 16;
    private static final float FIRST_PERSON_Y = -0.40F;
    private static final float FIRST_PERSON_Z = -0.34F;
    private static final Map<Player, Track> TRACKS = new WeakHashMap<>();

    private CastClientEvents() {
    }

    /** Follows one player's synced state and adds the timing, which stays on this client. */
    private static final class Track {
        private MoveCast shown = MoveCast.NONE;
        private float since;
        private float amount;
        private float last;
        private boolean right = true;

        private void advance(Player player, float now) {
            MoveCast cast = MoveCasting.cast(player);
            float step = Mth.clamp(now - last, 0, 5);
            last = now;
            boolean active = cast.phase() != MoveCast.Phase.NONE;
            if (active && (cast.phase() != shown.phase() || cast.serial() != shown.serial())) {
                if (cast.phase() == MoveCast.Phase.CHARGING || cast.charge() == 0) {
                    right = KiAttacks.castingArm(player) == HumanoidArm.RIGHT;
                }
                shown = cast;
                // The same pose goes on.
                if (cast.phase() != MoveCast.Phase.STRUGGLING) {
                    since = now;
                }
            }
            // Out of a released pose a little early, so the arms are down when it ends.
            boolean leaving = !active || cast.phase() == MoveCast.Phase.RELEASED
                    && now - since > cast.style().releaseTicks() - (cast.style() == MoveStyle.BLAST ? 3 : 4);
            float speed = shown.style() == MoveStyle.BLAST ? 1 / 2.0F : 1 / 4.0F;
            amount = Mth.clamp(amount + (leaving ? -step : step) * (leaving ? 1 / 4.0F : speed), 0, 1);
        }

        private CastFrame frame(float now, boolean firstPerson) {
            return amount <= 0 ? null : new CastFrame(shown.style(), shown.phase() != MoveCast.Phase.CHARGING,
                    now - since, CastFrame.ease(amount), right, firstPerson);
        }
    }

    private static Track track(Player player, float partialTick) {
        float now = player.tickCount + partialTick;
        Track track = TRACKS.computeIfAbsent(player, ignored -> new Track());
        track.advance(player, now);
        return track;
    }

    private static float partialTick() {
        return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
    }

    // Controls

    @SubscribeEvent
    public static void holdHands(InputEvent.InteractionKeyMappingTriggered event) {
        var player = Minecraft.getInstance().player;
        if (player != null && !event.isPickBlock() && MoveCasting.holdsBack(player)) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void noSprint(MovementInputUpdateEvent event) {
        if (event.getEntity() instanceof LocalPlayer player && MoveCasting.holdsBack(player)) {
            Input keys = event.getInput().keyPresses;
            event.getInput().keyPresses = new Input(keys.forward(), keys.backward(), keys.left(), keys.right(),
                    keys.jump(), keys.shift(), false);
            player.setSprinting(false);
        }
    }

    // Third person

    @SubscribeEvent
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void renderState(RegisterRenderStateModifiersEvent event) {
        // Passed raw: the typed form rejects AvatarRenderer's two-part entity bound at startup.
        event.registerEntityModifier(
                (Class) AvatarRenderer.class,
                (Entity entity, EntityRenderState renderState) -> {
                    if (entity instanceof Player player && renderState instanceof AvatarRenderState state) {
                        float partialTick = state.partialTick;
                        Track track = track(player, partialTick);
                        var awakening = AwakeningScene.frame(player, partialTick);
                        AwakeningScene.bareHead(player, state);
                        state.lightCoords = AwakeningScene.light(player, state.lightCoords);
                        var cast = Guard.isUp(player) ? null : track.frame(player.tickCount + partialTick, false);
                        var pole = PoleArms.wear(player, state);
                        if (awakening != null || cast != null || Guard.isUp(player)) {
                            PoleArms.drop(state);
                            pole = null;
                        }
                        var sitting = Meditation.frame(player, state);
                        if (sitting != null) {
                            PoleArms.drop(state);
                        }
                        wear(state, awakening != null ? awakening : sitting != null ? sitting : cast != null ? cast : pole);
                    }
                });
    }

    /** Puts a render state into a pose, or out of any. */
    public static void wear(AvatarRenderState state, ArmFrame frame) {
        state.setRenderData(CastPose.FRAME, frame);
        state.setRenderData(ArmBends.KEY, null);
        if (frame == null) {
            return;
        }
        // An open hand holds nothing.
        if (frame.uses(true)) {
            state.rightHandItemState.clear();
        }
        if (frame.uses(false)) {
            state.leftHandItemState.clear();
        }
        // The pose covers both arms, and vanilla asks only one of them when the other is two-handed.
        state.rightArmPose = CastPose.PROXY.getValue();
        state.leftArmPose = CastPose.PROXY.getValue();
        // A punch still swinging would fight over the same arms.
        state.attackTime = 0;
    }

    /** Energy gathering in the hands, for everyone who can see it. */
    @SubscribeEvent
    public static void submitEnergy(SubmitCustomGeometryEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        var camera = event.getLevelRenderState().cameraRenderState;
        float partialTick = partialTick();
        for (Player player : minecraft.level.players()) {
            if (player.isInvisible() || player.isSpectator()) {
                continue;
            }
            Track track = track(player, partialTick);
            float now = player.tickCount + partialTick;
            boolean firstPerson = player == minecraft.getCameraEntity()
                    && minecraft.options.getCameraType().isFirstPerson();
            CastFrame frame = track.frame(now, firstPerson);
            // From inside, the glow round the body would only be fog.
            if (frame == null || !gathering(track, now) || firstPerson && frame.style() == MoveStyle.BURST) {
                continue;
            }
            Vec3 position = player.getPosition(partialTick);
            if (position.distanceToSqr(camera.pos) > MAX_DISTANCE * MAX_DISTANCE) {
                continue;
            }
            float charge = charge(track, now);
            float radius = radius(track.shown, charge);
            float bodyYaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
            Vec3 at;
            if (firstPerson) {
                // Beside the hands as they are drawn in this view.
                at = player.getEyePosition(partialTick)
                        .add(new Vec3(firstPersonEnergy(frame, radius).rotate(camera.orientation)));
            } else {
                Vector3f local = CastPose.aim(frame.energy(radius), frame, player.getXRot(partialTick) * Mth.DEG_TO_RAD,
                        Mth.wrapDegrees(player.getYRot(partialTick) - bodyYaw) * Mth.DEG_TO_RAD);
                // The model has x to the left, y down and z backward.
                Vec3 forward = Vec3.directionFromRotation(0, bodyYaw);
                Vec3 toLeft = Vec3.directionFromRotation(0, bodyYaw - 90);
                float pixel = MODEL_SCALE * player.getScale();
                at = position.add(toLeft.scale(local.x * pixel)).add(forward.scale(-local.z * pixel))
                        .add(0, (24 - local.y) * pixel, 0);
                if (player.isCrouching()) {
                    at = at.add(0, -0.25, 0);
                }
            }
            float time = AuraPainter.seconds();
            float alpha = Math.min(1, frame.amount() * 1.4F);
            PoseStack poseStack = event.getPoseStack();
            poseStack.pushPose();
            poseStack.translate(at.x - camera.pos.x, at.y - camera.pos.y, at.z - camera.pos.z);
            KiPlane.facing(poseStack, event.getSubmitNodeCollector(), camera.orientation, sink ->
                    draw(new KiFlames(sink), track.shown, frame, 0, 0, radius, charge, alpha, time, player.getId()));
            if (frame.style() == MoveStyle.DISC) {
                KiPlane.on(poseStack, event.getSubmitNodeCollector(), new Vector3f(1, 0, 0), new Vector3f(0, 0, 1),
                        sink -> new KiFlames(sink).blade(0, 0, radius, 1, track.shown.color(), track.shown.core(),
                                alpha, time));
            } else if (frame.style() == MoveStyle.BARRAGE) {
                // The other hand holds its own.
                Vector3f across = firstPerson ? new Vector3f(1, 0, 0).rotate(camera.orientation)
                        : Vec3.directionFromRotation(0, bodyYaw - 90).toVector3f();
                float apart = 9.2F / 16;
                float side = track.right == firstPerson ? -apart : apart;
                poseStack.translate(across.x * side, across.y * side, across.z * side);
                KiPlane.facing(poseStack, event.getSubmitNodeCollector(), camera.orientation, sink -> draw(
                        new KiFlames(sink), track.shown, frame, 0, 0, radius, charge, alpha, time, player.getId() + 9));
            } else if (frame.style() != MoveStyle.BURST && frame.style() != MoveStyle.FLASH && alpha > 0.8F) {
                KiPlane.solidBall(poseStack, event.getSubmitNodeCollector(), camera.orientation,
                        radius * KiProjectileRenderer.solid(track.shown.trim()));
            }
            poseStack.popPose();
        }
    }

    /** Whether there is energy to see: until it is let go, and for a blink in the hand of a blast. */
    private static boolean gathering(Track track, float now) {
        return track.shown.phase() == MoveCast.Phase.CHARGING ? track.amount > 0
                : track.shown.style() == MoveStyle.BLAST && now - track.since < 3;
    }

    private static float charge(Track track, float now) {
        return track.shown.charge() == 0 ? 1 : Mth.clamp((now - track.since) / track.shown.charge(), 0, 1);
    }

    /** Size of the gathered energy in blocks. */
    static float radius(MoveCast cast, float charge) {
        return switch (cast.style()) {
            case BLAST -> 0.12F;
            case WAVE -> 0.08F + 0.16F * charge * Math.min(1.6F, cast.size() / 0.5F);
            case BOMB -> 0.15F + (cast.size() - 0.15F) * CastFrame.ease(charge);
            case BURST -> 1.25F - 0.25F * charge;
            case BARRAGE -> 0.07F + 0.09F * charge;
            case FLASH -> 0.05F + 0.10F * charge;
            case DISC -> 0.12F + (cast.size() - 0.12F) * CastFrame.ease(charge);
        };
    }

    /** Shared with the menu preview. */
    static void draw(KiFlames flames, MoveCast cast, CastFrame frame, float x, float y, float radius, float charge,
                     float alpha, float time, int seed) {
        if (frame.style() == MoveStyle.BURST) {
            // Held in close round the body, brighter and tighter as it builds.
            flames.gather(x, y, 2.4F, 0.35F, AuraMesh.lighten(cast.color(), 0.4F),
                    alpha * (0.4F + 0.6F * charge), time, seed);
            flames.glow(x, y, 0.35F + 0.65F * charge, cast.color(), alpha * 0.35F * (0.3F + 0.7F * charge));
            return;
        }
        if (frame.style() != MoveStyle.BLAST) {
            flames.gather(x, y, radius * 2.4F + 0.5F, radius * 0.7F,
                    AuraMesh.lighten(cast.color(), 0.4F), alpha, time, seed);
        }
        float full = charge >= 1 ? 1 + 0.06F * Mth.sin(time * 14) : 1;
        if (frame.style() == MoveStyle.DISC) {
            flames.blade(x, y, radius, 0.12F, cast.color(), cast.core(), alpha, time);
            return;
        }
        flames.energy(cast.trim(), x, y, radius * full, cast.color(), cast.core(), alpha, time, seed, 0, 1, 0.25F, 0);
    }

    // First person

    /** Moves the arms to where this view can see them. */
    private static Vector3f viewShift(CastFrame frame) {
        return switch (frame.style()) {
            case BLAST, BARRAGE -> new Vector3f(0, 0.14F, 0);
            case FLASH -> new Vector3f(0, -0.34F, -0.30F);
            case DISC -> new Vector3f(0, frame.released() ? -0.35F * (1 - CastFrame.ease(frame.time() / 4.5F)) : -0.35F,
                    -0.55F);
            case WAVE -> new Vector3f(0, frame.released() ? 0.08F * CastFrame.ease(frame.time() / 3) : 0, 0);
            case BOMB -> new Vector3f(0, -0.45F, -0.55F);
            case BURST -> new Vector3f(0, 0.22F, -0.20F);
        };
    }

    /** Relative to the camera: x right, y up, z backward. */
    private static Vector3f firstPersonEnergy(CastFrame frame, float radius) {
        if (frame.style() == MoveStyle.BOMB) {
            // High enough to leave the view clear, low enough to see it grow.
            return new Vector3f(0, 0.95F + radius * 1.15F, -1.5F - radius * 0.3F);
        }
        if (frame.style() == MoveStyle.DISC) {
            return new Vector3f(frame.right() ? 0.45F : -0.45F, 0.78F + radius * 0.25F, -1.5F - radius * 0.4F);
        }
        Vector3f local = frame.energy(radius);
        return new Vector3f(-local.x / 16, FIRST_PERSON_Y - local.y / 16, FIRST_PERSON_Z + local.z / 16)
                .add(viewShift(frame));
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void renderHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isScoping() || event.isCanceled() || Guard.isUp(player)) {
            return;
        }
        float now = player.tickCount + partialTick();
        CastFrame frame = track(player, partialTick()).frame(now, true);
        HumanoidArm arm = event.getHand() == InteractionHand.MAIN_HAND
                ? player.getMainArm() : player.getMainArm().getOpposite();
        boolean right = arm == HumanoidArm.RIGHT;
        if (frame == null || !frame.uses(right)) {
            return;
        }
        event.setCanceled(true);
        if (player.isInvisible()) {
            return;
        }
        int side = right ? 1 : -1;
        var pose = event.getPoseStack();
        // First what was held drops out of view, then the hand comes up. The same backward.
        var held = event.getItemStack();
        float lower = held.isEmpty() ? 1 : Mth.clamp(frame.amount() * 2, 0, 1);
        if (lower < 1) {
            pose.pushPose();
            pose.translate(side * 0.56F, -0.52F - lower * 0.8F, -0.72F);
            Minecraft.getInstance().gameRenderer.itemInHandRenderer.renderItem(player, held,
                    right ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                    pose, event.getSubmitNodeCollector(), event.getPackedLight());
            pose.popPose();
            return;
        }
        float enter = held.isEmpty() ? frame.amount() : Mth.clamp(frame.amount() * 2 - 1, 0, 1);
        // Already locked to the view, so the hands need no aiming.
        ArmReach reach = CastPose.reach(frame, right, 0, 0);
        Vector3f shoulder = CastPose.shoulder(right, frame.hands().twist() * frame.amount());
        pose.pushPose();
        Vector3f shift = viewShift(frame);
        pose.translate(shift.x, shift.y + FIRST_PERSON_Y - (1 - enter) * 0.7F, shift.z + FIRST_PERSON_Z);
        // Player models are upside down and mirrored.
        pose.scale(-1, -1, 1);
        pose.translate(shoulder.x / 16, shoulder.y / 16, shoulder.z / 16);
        pose.mulPose(new Quaternionf(reach.shoulder()));
        PlayerLooks.shape(player).scaleArm(pose);
        var skin = PlayerLooks.skin(player);
        BentArms.draw(pose, event.getSubmitNodeCollector(),
                RenderTypes.entityTranslucent(skin.body().texturePath()), event.getPackedLight(),
                OverlayTexture.NO_OVERLAY, right, skin.model() == PlayerModelType.SLIM,
                true,
                reach.bend(), 0);
        pose.popPose();
    }

    /** How far the local player's charge is, for the HUD, or -1 when not charging. */
    public static float localCharge(LocalPlayer player) {
        Track track = TRACKS.get(player);
        return track == null || track.shown.phase() != MoveCast.Phase.CHARGING
                || MoveCasting.cast(player).phase() != MoveCast.Phase.CHARGING || track.shown.charge() == 0
                ? -1 : charge(track, player.tickCount + partialTick());
    }
}
