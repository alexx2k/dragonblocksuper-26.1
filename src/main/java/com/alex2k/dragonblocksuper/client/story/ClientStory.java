package com.alex2k.dragonblocksuper.client.story;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.network.DialoguePayload;
import com.alex2k.dragonblocksuper.network.StorySyncPayload;
import com.alex2k.dragonblocksuper.story.Quest;
import com.alex2k.dragonblocksuper.story.Story;
import com.alex2k.dragonblocksuper.story.StoryProgress;
import com.alex2k.dragonblocksuper.story.StorySites;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterRangeSelectItemModelPropertyEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/** What this client knows of the story. It only ever displays it. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class ClientStory {
    private static Map<Identifier, Quest> quests = Map.of();
    private static Map<Identifier, BlockPos> sites = Map.of();
    private static DialoguePayload waiting;

    private ClientStory() {
    }

    @SubscribeEvent
    public static void payloads(RegisterClientPayloadHandlersEvent event) {
        event.register(StorySyncPayload.TYPE, (payload, context) -> {
            quests = payload.quests();
            sites = payload.sites();
        });
        event.register(DialoguePayload.TYPE, (payload, context) -> waiting = payload);
    }

    @SubscribeEvent
    public static void radarNeedle(RegisterRangeSelectItemModelPropertyEvent event) {
        event.register(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "radar_needle"), RadarNeedle.MAP_CODEC);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        quests = Map.of();
        sites = Map.of();
        waiting = null;
    }

    /** Dialogue waits for an open inventory or chat to close. A newer one replaces what is on screen. */
    @SubscribeEvent
    public static void openDialogue(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (waiting != null && minecraft.player != null
                && (minecraft.screen == null || minecraft.screen instanceof DialogueScreen)) {
            if (minecraft.player.isAlive()) {
                minecraft.setScreen(new DialogueScreen(waiting));
            }
            waiting = null;
        }
    }

    public static StoryProgress progress() {
        var player = Minecraft.getInstance().player;
        return player == null ? StoryProgress.EMPTY : Story.progress(player);
    }

    public static Optional<Quest> quest(Identifier id) {
        return Optional.ofNullable(quests.get(id));
    }

    public static Optional<Quest.Step> step() {
        var progress = progress();
        return progress.quest().flatMap(ClientStory::quest)
                .filter(quest -> progress.step() >= 0 && progress.step() < quest.steps().size())
                .map(quest -> quest.steps().get(progress.step()));
    }

    /** Whether the way is hidden until the player gets another radar from Bulma. */
    public static boolean needsRadar() {
        var player = Minecraft.getInstance().player;
        // Only for finding the way. Once there, the fight or the talk matters more than a lost radar.
        return player != null && step().filter(step -> step.type() == Quest.Type.REACH)
                .flatMap(Quest.Step::site).filter(site -> !site.equals(StorySites.CELL)).isPresent()
                && progress().quest().flatMap(ClientStory::quest).filter(Quest::radar).isPresent()
                && !Story.carriesRadar(player);
    }

    /** Where to go next, if that is a place, is known, and is in this dimension. */
    public static Optional<BlockPos> destination() {
        var level = Minecraft.getInstance().level;
        if (level == null || level.dimension() != Level.OVERWORLD) {
            return Optional.empty();
        }
        if (progress().quest().isEmpty() && progress().completed().contains(Story.FINALE)) {
            return Optional.ofNullable(sites.get(StorySites.HOUSE));
        }
        return step().flatMap(Quest.Step::site)
                .map(site -> sites.get(needsRadar() ? StorySites.CAMP : site));
    }

    /** Stars of the story balls found so far. */
    public static TreeSet<Integer> dragonBalls() {
        var balls = new TreeSet<Integer>();
        for (Identifier id : progress().completed()) {
            if (id.equals(Story.WISH)) {
                balls.clear();
                continue;
            }
            quest(id).ifPresent(quest -> balls.addAll(quest.rewards().dragonBalls()));
        }
        if (progress().quest().filter(Story.WISH::equals).isPresent() && progress().step() >= 2) {
            balls.add(1);
        }
        return balls;
    }
}
