package com.alex2k.dragonblocksuper.client.story;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.story.StorySites;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Brings the ring closer for somebody who watches a match from the stand. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class StandView {
    private static final float ZOOM = 0.45F;
    private static final float STEP = 0.05F;
    private static final double FRONT_ROW = 15;
    private static final double RANGE = 32;
    private static final double NEIGHBOURS = 9;

    private static float closeness;
    private static float before;

    private StandView() {
    }

    /** Names of those in the row in front would cover the ring. */
    public static boolean hidesName(Entity other) {
        return closeness > 0 && other.distanceToSqr(Minecraft.getInstance().player) < NEIGHBOURS * NEIGHBOURS;
    }

    private static boolean isWatching() {
        var player = Minecraft.getInstance().player;
        return player != null && SceneSkip.isWatching()
                && ClientStory.step().flatMap(step -> step.site()).filter(StorySites.ARENA_RING::equals).isPresent()
                && ClientStory.stepPlace().filter(ring -> player.getX() - ring.getX() > FRONT_ROW
                        && ring.closerToCenterThan(player.position(), RANGE)).isPresent();
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        before = closeness;
        closeness = Mth.clamp(closeness + (isWatching() ? STEP : -STEP), 0, 1);
    }

    @SubscribeEvent
    public static void zoom(ViewportEvent.ComputeFov event) {
        if (event.usedConfiguredFov() && closeness > 0) {
            float effects = Minecraft.getInstance().options.fovEffectScale().get().floatValue();
            float now = (float) Mth.smoothstep(Mth.lerp(event.getPartialTick(), before, closeness));
            event.setFOV(event.getFOV() * (1 - ZOOM * now * effects));
        }
    }
}
