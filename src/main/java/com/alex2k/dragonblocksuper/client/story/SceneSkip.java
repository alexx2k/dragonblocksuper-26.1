package com.alex2k.dragonblocksuper.client.story;

import com.alex2k.dragonblocksuper.ClientConfig;
import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.form.AwakeningScene;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.network.JournalPayload;
import com.alex2k.dragonblocksuper.story.Quest;
import com.alex2k.dragonblocksuper.story.encounter.Encounters;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Holding Sneak for a second skips a scene. What this player has seen is kept on this computer, so a new world can pass
 * over it by itself if they want that.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class SceneSkip {
    private static final int HOLD_TICKS = 20;
    private static final double RANGE = 48;
    private static final int WIDTH = 150;
    /** Asking again now and then is harmless, and the scene may only start later. */
    private static final int ASK_EVERY = 20;

    private static int held;
    private static Identifier watching;

    private SceneSkip() {
    }

    static boolean seen(String what) {
        return ClientConfig.SEEN_SCENES.get().contains(what);
    }

    static void markSeen(String what) {
        if (!seen(what)) {
            List<String> all = new ArrayList<>(ClientConfig.SEEN_SCENES.get());
            all.add(what);
            ClientConfig.SEEN_SCENES.set(all);
            ClientConfig.SEEN_SCENES.save();
        }
    }

    static boolean isWatching() {
        return watching != null;
    }

    /** The scene in front of the player, or null. */
    private static Identifier scene() {
        var player = Minecraft.getInstance().player;
        if (player == null || !player.isAlive() || player.isSpectator()) {
            return null;
        }
        if (AwakeningScene.watching() != null) {
            return AwakeningScene.watching();
        }
        return ClientStory.step().filter(step -> step.type() == Quest.Type.ENCOUNTER)
                .flatMap(Quest.Step::encounter).filter(Encounters::isScene)
                .filter(id -> ClientStory.stepPlace().filter(at -> at.closerToCenterThan(player.position(), RANGE)).isPresent())
                .orElse(null);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.isPaused()) {
            return;
        }
        var now = scene();
        if (watching != null && !watching.equals(now) && watching.getPath().startsWith("awakening/")) {
            markSeen(watching.toString());
        } else if (watching != null && !watching.equals(now) && minecraft.player != null
                && !ClientStory.progress().quest().isEmpty()) {
            // Over, by itself or skipped. Walking away does not count.
            if (ClientStory.step().flatMap(Quest.Step::encounter).filter(watching::equals).isEmpty()) {
                markSeen(watching.toString());
            }
        }
        watching = now;
        if (now == null) {
            held = 0;
            return;
        }
        if (ClientConfig.SKIP_SEEN.get() && seen(now.toString())) {
            if (minecraft.player.tickCount % ASK_EVERY == 0) {
                ClientPacketDistributor.sendToServer(JournalPayload.skipScene());
            }
            return;
        }
        held = minecraft.screen == null && minecraft.options.keyShift.isDown() ? held + 1 : 0;
        if (held >= HOLD_TICKS && (held - HOLD_TICKS) % ASK_EVERY == 0) {
            ClientPacketDistributor.sendToServer(JournalPayload.skipScene());
        }
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        var minecraft = Minecraft.getInstance();
        if (watching == null || AwakeningScene.isPlaying() && !AwakeningScene.isBuilding()
                || minecraft.options.hideGui || minecraft.screen != null) {
            return;
        }
        // Inside the lower bar of a film, otherwise in a corner, clear of whoever is being watched.
        int x = AwakeningScene.isPlaying() ? (g.guiWidth() - WIDTH) / 2 : g.guiWidth() - WIDTH - 6;
        int y = AwakeningScene.isPlaying() ? g.guiHeight() - AwakeningScene.bar(g.guiHeight()) / 2 - 8 : 6;
        g.fill(x, y, x + WIDTH, y + 17, 0xB0111B2E);
        ClassicUi.centered(g, minecraft.font, Component.translatable("hud.dragonblocksuper.scene.skip",
                minecraft.options.keyShift.getTranslatedKeyMessage()), x + WIDTH / 2, y + 3, WIDTH - 8, ClassicUi.MUTED);
        float part = Math.min(1, (held == 0 ? 0 : held + deltaTracker.getGameTimeDeltaPartialTick(false)) / HOLD_TICKS);
        g.fill(x + 4, y + 13, x + WIDTH - 4, y + 15, ClassicUi.INSET);
        g.fill(x + 4, y + 13, x + 4 + Math.round((WIDTH - 8) * part), y + 15, ClassicUi.CYAN);
    }
}
