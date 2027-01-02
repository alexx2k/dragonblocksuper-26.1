package com.alex2k.dragonblocksuper.client.story;

import com.alex2k.dragonblocksuper.ClientConfig;
import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.form.AwakeningScene;
import com.alex2k.dragonblocksuper.network.AbilityEditsPayload;
import com.alex2k.dragonblocksuper.player.ability.AbilityEdits;
import com.alex2k.dragonblocksuper.network.ChapterResultsPayload;
import com.alex2k.dragonblocksuper.network.DialogueClosedPayload;
import com.alex2k.dragonblocksuper.network.DialoguePayload;
import com.alex2k.dragonblocksuper.network.StorySyncPayload;
import com.alex2k.dragonblocksuper.network.WishPayload;
import com.alex2k.dragonblocksuper.player.data.Journey;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.story.Cast;
import com.alex2k.dragonblocksuper.story.Challenges;
import com.alex2k.dragonblocksuper.story.Quest;
import com.alex2k.dragonblocksuper.story.Story;
import com.alex2k.dragonblocksuper.story.StoryProgress;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import com.alex2k.dragonblocksuper.story.StorySites;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterConditionalItemModelPropertyEvent;
import net.neoforged.neoforge.client.event.RegisterRangeSelectItemModelPropertyEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import org.jspecify.annotations.Nullable;

/** What this client knows of the story. It only ever displays it. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class ClientStory {
    private static Map<Identifier, Quest> quests = Map.of();
    private static Map<Identifier, BlockPos> sites = Map.of();
    private static DialoguePayload waiting;
    /** Something that has to wait for the player to close what is open. */
    private static Supplier<Screen> next;
    private static Identifier tracked;

    private ClientStory() {
    }

    @SubscribeEvent
    public static void payloads(RegisterClientPayloadHandlersEvent event) {
        event.register(StorySyncPayload.TYPE, (payload, context) -> {
            quests = payload.quests();
            sites = payload.sites();
        });
        event.register(AbilityEditsPayload.TYPE, (payload, context) -> AbilityEdits.use(payload.result()));
        event.register(DialoguePayload.TYPE, (payload, context) -> waiting = payload);
        event.register(ChapterResultsPayload.TYPE, (payload, context) -> next = () -> new ResultsScreen(payload));
        event.register(WishPayload.TYPE, (payload, context) -> {
            next = payload.open() ? WishScreen::new : null;
            if (!payload.open() && Minecraft.getInstance().screen instanceof WishScreen) {
                Minecraft.getInstance().setScreen(null);
            }
        });
    }

    @SubscribeEvent
    public static void radarNeedle(RegisterRangeSelectItemModelPropertyEvent event) {
        event.register(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "radar_needle"), RadarNeedle.MAP_CODEC);
    }

    @SubscribeEvent
    public static void radarSignal(RegisterConditionalItemModelPropertyEvent event) {
        event.register(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "radar_signal"), RadarSignal.MAP_CODEC);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        quests = Map.of();
        sites = Map.of();
        waiting = null;
        next = null;
        tracked = null;
    }

    /** Dialogue waits for an open inventory or chat to close. A newer one replaces what is on screen. */
    @SubscribeEvent
    public static void openDialogue(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (waiting != null && minecraft.player != null
                && !AwakeningScene.isPlaying()
                && (minecraft.screen == null || minecraft.screen instanceof DialogueScreen)) {
            if (minecraft.player.isAlive()) {
                // Whoever has read it before can have it closed at once. The server hears the same as after reading.
                if (ClientConfig.SKIP_SEEN.get() && waiting.lines().stream().allMatch(line -> SceneSkip.seen(line.text()))) {
                    ClientPacketDistributor.sendToServer(new DialogueClosedPayload(waiting.dialogue()));
                } else {
                    minecraft.setScreen(new DialogueScreen(waiting));
                }
            }
            waiting = null;
        } else if (next != null && !AwakeningScene.isPlaying() && minecraft.player != null && minecraft.screen == null && minecraft.player.isAlive()) {
            minecraft.setScreen(next.get());
            next = null;
        }
        if (tracked != null && minecraft.player != null && trackedPlace()
                .filter(at -> minecraft.player.distanceToSqr(at.getX(), minecraft.player.getY(), at.getZ()) < 15 * 15).isPresent()) {
            tracked = null;
        }
    }

    public static StoryProgress progress() {
        var player = Minecraft.getInstance().player;
        return player == null ? StoryProgress.EMPTY : Story.progress(player);
    }

    public static Optional<Quest> quest(Identifier id) {
        return Optional.ofNullable(quests.get(id));
    }

    /** Whether this copy of a character is for players at another point of the story. */
    public static boolean isHidden(StoryNpc npc) {
        var site = npc.livesAt();
        if (site == null) {
            return false;
        }
        var progress = progress();
        var finale = quest(Story.FINALE);
        boolean ape = StorySites.CELL.equals(site) && npc.npcId().equals(StoryNpc.GOKU) && progress.quest().filter(Story.FINALE::equals).isPresent()
                && finale.filter(quest -> progress.step() == quest.indexOf("step2")).isPresent();
        return ape || !Cast.isHere(site, npc.npcId(), progress, ClientStory::quest);
    }

    private static final double LESSON_RANGE = 32;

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
        if (tracked != null) {
            return trackedPlace();
        }
        var challenge = challenge();
        if (challenge.isPresent()) {
            return challenge.map(found -> sites.get(found.site()));
        }
        if (hunting()) {
            var ball = nearestBall();
            return ball.isPresent() ? ball : Optional.ofNullable(sites.get(StorySites.HOUSE));
        }
        var place = step().flatMap(Quest.Step::site).map(site -> sites.get(needsRadar() ? StorySites.CAMP : site));
        // Roshi is to be felt, not followed.
        boolean feeling = step().flatMap(Quest.Step::encounter).filter(StorySites.id("sense_lesson")::equals).isPresent();
        return place.filter(at -> !feeling || !at.closerToCenterThan(Minecraft.getInstance().player.position(), LESSON_RANGE));
    }

    /** Where the current step takes place, whatever else the player is following. */
    static Optional<BlockPos> stepPlace() {
        return step().flatMap(Quest.Step::site).map(sites::get);
    }

    public static Optional<Challenges.Challenge> challenge() {
        var player = Minecraft.getInstance().player;
        return player == null ? Optional.empty() : Challenges.current(player);
    }

    /** A place chosen on the map, or null. Only this client knows about it. */
    public static @Nullable Identifier tracked() {
        return tracked;
    }

    static void track(@Nullable Identifier place) {
        tracked = place;
    }

    private static Optional<BlockPos> trackedPlace() {
        return Optional.ofNullable(tracked).map(place -> Journey.of(Minecraft.getInstance().player).places().get(place));
    }

    /** Whether the search for the balls after the story is on. */
    static boolean hunting() {
        return progress().quest().isEmpty() && searching();
    }

    /** The same, also while a later chapter goes on. The tracker is the chapter's then, the radar still finds balls. */
    private static boolean searching() {
        return progress().completed().contains(Story.FINALE);
    }

    /** What the radar points to. */
    static Optional<BlockPos> radarTarget() {
        var level = Minecraft.getInstance().level;
        if (level != null && level.dimension() == Level.OVERWORLD && tracked == null && challenge().isEmpty() && searching()) {
            var ball = nearestBall();
            if (ball.isPresent()) {
                return ball;
            }
        }
        return destination();
    }

    /** The closest ball the player still needs, while they can be found. */
    static Optional<BlockPos> nearestBall() {
        var player = Minecraft.getInstance().player;
        var journey = Journey.of(player);
        return player.getExistingData(ModAttachments.BALL_PLACES).orElse(Map.of()).entrySet().stream()
                .filter(entry -> !journey.hasBall(entry.getKey())).map(Map.Entry::getValue)
                .min(Comparator.comparingDouble(at -> player.distanceToSqr(at.getX(), player.getY(), at.getZ())));
    }

    /** Stars of the balls the player has now, in the story or in the search after it. */
    public static TreeSet<Integer> dragonBalls() {
        var balls = new TreeSet<Integer>();
        var player = Minecraft.getInstance().player;
        if (player != null && searching()) {
            for (int stars = 1; stars <= Journey.BALLS; stars++) {
                if (Journey.of(player).hasBall(stars)) {
                    balls.add(stars);
                }
            }
            return balls;
        }
        for (Identifier id : progress().completed()) {
            if (id.equals(Story.WISH)) {
                balls.clear();
                continue;
            }
            quest(id).ifPresent(quest -> balls.addAll(quest.rewards().dragonBalls()));
        }
        if (progress().quest().filter(Story.WISH::equals).flatMap(ClientStory::quest)
                .filter(quest -> progress().isPast(quest, "step1")).isPresent()) {
            // Pilaf has them, and the player never gets them back.
            balls.clear();
        }
        return balls;
    }
}
