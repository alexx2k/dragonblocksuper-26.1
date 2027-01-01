package com.alex2k.dragonblocksuper.client.combat;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.client.form.AwakeningScene;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.client.party.ClientParty;
import com.alex2k.dragonblocksuper.client.story.ClientStory;
import com.alex2k.dragonblocksuper.item.ScouterItem;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import java.util.function.Predicate;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.jspecify.annotations.Nullable;

/**
 * Keeps the view on one opponent, so walking sideways circles them. The view turns smoothly and at a limited speed, so a
 * quick dodge still gets away from it for a moment. Only the view changes: the server aims by where the player looks.
 * A flick of the mouse moves on to the next opponent on that side.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class LockOn {
    private static final double RANGE = 40;
    private static final double KEEP_RANGE = 56;
    /** Degrees from the middle of the screen in which a new target is found. */
    private static final float SEARCH_ANGLE = 40;
    /** How many degrees further away someone peaceful counts as being. */
    private static final float PEACEFUL_PENALTY = 25;
    private static final int LOSE_SIGHT_TICKS = 60;
    private static final float FOLLOW_SPEED = 11;
    private static final float MAX_DEGREES_PER_SECOND = 420;
    private static final float FLICK_DEGREES = 22;
    private static final long FLICK_PAUSE_MILLIS = 350;
    /** Entity.turn scales its input by this. */
    private static final double TURN_SCALE = 0.15;

    private static @Nullable LivingEntity target;
    private static int hiddenTicks;
    private static float lastYaw;
    private static float flick;
    private static long lastFrame;
    private static long switchedAt;

    private LockOn() {
    }

    public static @Nullable LivingEntity target() {
        return target;
    }

    public static void toggle(LocalPlayer player) {
        if (target != null) {
            target = null;
            click(ModSounds.GADGET_LOCK_OFF.get());
            return;
        }
        var found = search(player, SEARCH_ANGLE, entity -> true);
        if (found == null) {
            Minecraft.getInstance().gui.setOverlayMessage(
                    Component.translatable("hud.dragonblocksuper.lock_on.none"), false);
        } else {
            lock(player, found);
        }
    }

    private static void lock(LocalPlayer player, LivingEntity entity) {
        click(ModSounds.GADGET_LOCK_ON.get());
        target = entity;
        Minecraft.getInstance().gui.setOverlayMessage(Component.empty(), false);
        hiddenTicks = 0;
        flick = 0;
        lastYaw = player.getYRot();
        lastFrame = switchedAt = Util.getMillis();
    }

    private static void click(SoundEvent sound) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, 1, 0.5F));
    }

    private static @Nullable LivingEntity search(LocalPlayer player, float angle, Predicate<LivingEntity> also) {
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (var entity : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(RANGE))) {
            double distance = player.distanceTo(entity);
            if (distance > RANGE || !valid(player, entity) || !also.test(entity)) {
                continue;
            }
            Vec3 to = aim(entity, 1).subtract(player.getEyePosition());
            double off = Math.toDegrees(Math.acos(Mth.clamp(player.getLookAngle().dot(to.normalize()), -1, 1)));
            double score = off + distance * 0.3 + (entity instanceof Enemy || entity instanceof Player ? 0 : PEACEFUL_PENALTY);
            if (off <= angle && score < bestScore && player.hasLineOfSight(entity)) {
                best = entity;
                bestScore = score;
            }
        }
        return best;
    }

    private static boolean valid(LocalPlayer player, LivingEntity entity) {
        return entity != player && entity.isAlive() && !entity.isRemoved() && entity.level() == player.level()
                && !entity.isSpectator() && !entity.isInvisibleTo(player) && !(entity instanceof ArmorStand)
                && entity.getVehicle() != player && player.getVehicle() != entity && entity.isPickable()
                && !(entity instanceof StoryNpc npc && ClientStory.isHidden(npc))
                && !player.isAlliedTo(entity) && !ClientParty.isFriend(entity)
                && !(entity instanceof OwnableEntity pet && pet.getOwner() == player);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        var player = Minecraft.getInstance().player;
        if (target == null) {
            return;
        }
        if (player == null || !player.isAlive() || player.isSpectator() || !valid(player, target)
                || player.distanceTo(target) > KEEP_RANGE) {
            target = null;
            return;
        }
        hiddenTicks = player.hasLineOfSight(target) ? 0 : hiddenTicks + 1;
        if (hiddenTicks > LOSE_SIGHT_TICKS) {
            target = null;
        }
    }

    /** Upper body, between frames. */
    private static Vec3 aim(Entity entity, float partialTick) {
        return entity.getPosition(partialTick).add(0, entity.getBbHeight() * 0.62, 0);
    }

    @SubscribeEvent
    public static void onFrame(RenderFrameEvent.Pre event) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (target == null || player == null) {
            return;
        }
        long now = Util.getMillis();
        float seconds = Math.min(0.1F, (now - lastFrame) / 1000.0F);
        lastFrame = now;
        if (minecraft.screen != null || minecraft.isPaused() || player.isScoping() || AwakeningScene.isPlaying()) {
            lastYaw = player.getYRot();
            flick = 0;
            return;
        }
        // Whatever turned since the last frame was the player's own mouse.
        flick = flick * (float) Math.exp(-seconds * 6) + Mth.wrapDegrees(player.getYRot() - lastYaw);
        if (Math.abs(flick) > FLICK_DEGREES && now - switchedAt > FLICK_PAUSE_MILLIS) {
            next(player, flick > 0);
        }

        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        turnTowards(player, aim(target, partialTick), partialTick, 0, 0, 1 - (float) Math.exp(-seconds * FOLLOW_SPEED),
                MAX_DEGREES_PER_SECOND * seconds);
        lastYaw = player.getYRot();
    }

    /**
     * Turns the view part of the way to a point.
     *
     * @param aside degrees to end up to the right of it
     * @param below degrees to end up below it
     * @param share how much of the way to go now
     * @param limit the most degrees to turn now
     */
    public static void turnTowards(LocalPlayer player, Vec3 point, float partialTick, float aside, float below, float share,
                                   float limit) {
        Vec3 to = point.subtract(player.getEyePosition(partialTick));
        double flat = to.horizontalDistance();
        float pitch = Math.min(90, (float) -Math.toDegrees(Mth.atan2(to.y, flat)) + below);
        // Right above or below someone the direction flips about, so the view holds still.
        float yaw = flat < 0.6 ? 0
                : Mth.wrapDegrees((float) Math.toDegrees(Mth.atan2(-to.x, to.z)) + aside - player.getYRot());
        player.turn(Mth.clamp(yaw * share, -limit, limit) / TURN_SCALE,
                Mth.clamp((pitch - player.getXRot()) * share, -limit, limit) / TURN_SCALE);
    }

    private static void next(LocalPlayer player, boolean right) {
        var from = target;
        float middle = bearing(player, from);
        var found = search(player, 100, entity -> {
            float side = Mth.wrapDegrees(bearing(player, entity) - middle);
            return entity != from && (right ? side > 0 : side < 0);
        });
        flick = 0;
        switchedAt = Util.getMillis();
        if (found != null) {
            lock(player, found);
        }
    }

    private static float bearing(Player player, Entity entity) {
        return (float) Math.toDegrees(Mth.atan2(-(entity.getX() - player.getX()), entity.getZ() - player.getZ()));
    }

    /** Corner brackets around the target, with its name and health. */
    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        var minecraft = Minecraft.getInstance();
        if (target == null || minecraft.player == null || minecraft.options.hideGui) {
            return;
        }
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        var box = target.getBoundingBox().move(target.getPosition(partialTick).subtract(target.position()));
        float left = Float.MAX_VALUE;
        float top = Float.MAX_VALUE;
        float right = -Float.MAX_VALUE;
        float bottom = -Float.MAX_VALUE;
        for (int corner = 0; corner < 8; corner++) {
            var at = minecraft.gameRenderer.projectPointToScreen(new Vec3((corner & 1) == 0 ? box.minX : box.maxX,
                    (corner & 2) == 0 ? box.minY : box.maxY, (corner & 4) == 0 ? box.minZ : box.maxZ));
            if (at.z > 1) {
                return; // Behind the camera.
            }
            float x = (float) (at.x + 1) / 2 * g.guiWidth();
            float y = (float) (1 - at.y) / 2 * g.guiHeight();
            left = Math.min(left, x);
            right = Math.max(right, x);
            top = Math.min(top, y);
            bottom = Math.max(bottom, y);
        }
        // Closes in when it catches someone.
        float settle = 1 - Mth.clamp((Util.getMillis() - switchedAt) / 180.0F, 0, 1);
        float grow = 3 + settle * settle * 14;
        int x0 = Math.round(Math.max(4, left - grow));
        int y0 = Math.round(Math.max(20, top - grow));
        int x1 = Math.round(Math.min(g.guiWidth() - 4, right + grow));
        int y1 = Math.round(Math.min(g.guiHeight() - 44, bottom + grow));
        if (x1 - x0 < 8 || y1 - y0 < 8) {
            int x = (x0 + x1) / 2;
            int y = (y0 + y1) / 2;
            x0 = x - 5;
            x1 = x + 5;
            y0 = y - 5;
            y1 = y + 5;
        }
        var worn = ScouterItem.worn(minecraft.player);
        int color = 0xFF000000 | (worn.getItem() instanceof ScouterItem scouter ? scouter.lens().color() : ClassicUi.GOLD);
        int arm = Mth.clamp(Math.min(x1 - x0, y1 - y0) / 4, 3, 10);
        bracket(g, x0, y0, 1, 1, arm, color);
        bracket(g, x1, y0, -1, 1, arm, color);
        bracket(g, x0, y1, 1, -1, arm, color);
        bracket(g, x1, y1, -1, -1, arm, color);

        int middle = (x0 + x1) / 2;
        int width = 44;
        ClassicUi.centered(g, minecraft.font, target.getDisplayName(), middle, y0 - 17, 120, ClassicUi.TEXT);
        ClassicUi.bar(g, middle - width / 2, y0 - 7, width, 5, target.getHealth() / Math.max(1, target.getMaxHealth()),
                0xE0483C);
    }

    private static void bracket(GuiGraphicsExtractor g, int x, int y, int right, int down, int arm, int color) {
        box(g, x - right, y - down, x + right * (arm + 1), y + down * 2, ClassicUi.OUTLINE);
        box(g, x - right, y - down, x + right * 2, y + down * (arm + 1), ClassicUi.OUTLINE);
        box(g, x, y, x + right * arm, y + down, color);
        box(g, x, y, x + right, y + down * arm, color);
    }

    private static void box(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color) {
        g.fill(Math.min(x0, x1), Math.min(y0, y1), Math.max(x0, x1), Math.max(y0, y1), color);
    }
}
