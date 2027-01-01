package com.alex2k.dragonblocksuper.client.story;

import com.alex2k.dragonblocksuper.ClientConfig;
import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.combat.LockOn;
import com.alex2k.dragonblocksuper.client.form.AwakeningScene;
import com.alex2k.dragonblocksuper.entity.character.AnimatedCharacter;
import com.alex2k.dragonblocksuper.story.Quest;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jspecify.annotations.Nullable;

/**
 * During a conversation the view turns to whoever is speaking, as with {@link LockOn} but calmer, and moves in a little.
 * For someone who is not there, or hidden behind a wall, it stays where it is.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class SpeakerFocus {
    private static final double RANGE = 48;
    private static final float FOLLOW_SPEED = 5.5F;
    private static final float MAX_DEGREES_PER_SECOND = 260;
    /** How long the turn takes to get going, so it does not start with a jerk. */
    private static final float EASE_SECONDS = 0.35F;
    private static final float ZOOM = 0.12F;
    /** In third person the own back would cover whoever is straight ahead. */
    private static final float SHOULDER_DEGREES = 26;
    private static final double SHOULDER_RANGE = 12;

    private static @Nullable String speaker;
    private static @Nullable LivingEntity target;
    private static float turningFor;
    private static float closeness;
    private static long lastFrame;

    private SpeakerFocus() {
    }

    /** @param key the speaker's name as a text key, or null once nobody speaks any more */
    static void on(@Nullable String key) {
        speaker = key;
        var found = key == null ? null : find(key);
        if (found != target) {
            target = found;
            turningFor = 0;
        }
    }

    /** Each tick of the conversation. Somebody may only just be arriving, or step out from behind a wall. */
    static void tick() {
        if (speaker != null && (target == null || target.isRemoved())) {
            on(speaker);
        }
    }

    /** Who the view is on right now. */
    public static @Nullable LivingEntity target() {
        return target;
    }

    private static @Nullable LivingEntity find(String key) {
        var player = Minecraft.getInstance().player;
        if (player == null || !ClientConfig.FACE_SPEAKER.get()) {
            return null;
        }
        LivingEntity nearest = null;
        for (var entity : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(RANGE))) {
            if (entity != player && entity.isAlive() && isNamed(entity, key) && !entity.isInvisible()
                    && !(entity instanceof StoryNpc npc && ClientStory.isHidden(npc))
                    && (nearest == null || player.distanceToSqr(entity) < player.distanceToSqr(nearest)) && inSight(player, entity)) {
                nearest = entity;
            }
        }
        return nearest;
    }

    private static boolean isNamed(LivingEntity entity, String key) {
        var type = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (entity instanceof StoryNpc npc) {
            return Quest.speakerKey(npc.npcId()).equals(key);
        }
        return Quest.speakerKey(type).equals(key) || entity instanceof AnimatedCharacter character
                && Quest.speakerKey(type.withPath(character.kind().id())).equals(key);
    }

    /** Glass and bars do not count, so the dragon can be seen from the cell. */
    private static boolean inSight(LocalPlayer player, Entity entity) {
        return player.level().clip(new ClipContext(player.getEyePosition(), entity.getEyePosition(), ClipContext.Block.VISUAL,
                ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    @SubscribeEvent
    public static void onFrame(RenderFrameEvent.Pre event) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        long now = Util.getMillis();
        float seconds = Math.min(0.1F, (now - lastFrame) / 1000.0F);
        lastFrame = now;
        boolean talking = target != null && player != null && !target.isRemoved() && target.level() == player.level()
                && player.isAlive() && minecraft.screen instanceof DialogueScreen && !AwakeningScene.isPlaying();
        // Someone who is only heard does not change the picture.
        boolean heard = target == null && minecraft.screen instanceof DialogueScreen;
        if (!heard) {
            closeness += ((talking ? 1 : 0) - closeness) * (1 - (float) Math.exp(-seconds * 5));
        }
        if (!talking) {
            if (!(minecraft.screen instanceof DialogueScreen)) {
                target = null;
                speaker = null;
            }
            return;
        }
        turningFor += seconds;
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float start = Mth.clamp(turningFor / EASE_SECONDS, 0, 1);
        // The panel covers the bottom of the screen, so the face belongs a little above the middle.
        float tall = minecraft.getWindow().getGuiScaledHeight();
        float lower = (float) Math.toDegrees(Math.atan(DialogueScreen.HEIGHT * 0.6 / tall
                * Math.tan(Math.toRadians(minecraft.options.fov().get() / 2.0))));
        boolean shoulder = minecraft.options.getCameraType() == CameraType.THIRD_PERSON_BACK
                && player.distanceTo(target) < SHOULDER_RANGE;
        LockOn.turnTowards(player, target.getEyePosition(partialTick), partialTick, shoulder ? SHOULDER_DEGREES : 0, lower,
                1 - (float) Math.exp(-seconds * FOLLOW_SPEED * start), MAX_DEGREES_PER_SECOND * seconds);
    }

    @SubscribeEvent
    public static void zoom(ViewportEvent.ComputeFov event) {
        if (closeness > 0.001F) {
            float effects = Minecraft.getInstance().options.fovEffectScale().get().floatValue();
            event.setFOV(event.getFOV() * (1 - ZOOM * closeness * effects));
        }
    }
}
