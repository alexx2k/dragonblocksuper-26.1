package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.story.Challenges;
import com.alex2k.dragonblocksuper.story.Story;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * Runs every fight and scene of the story, one at a time per encounter and shared by everyone there. It starts when a
 * player on that step comes close, starts over after 30 seconds with none of them inside, and credits all of them who
 * are inside when it is won. Others may help but gain nothing.
 */
public final class Encounters {
    private static final double STAGE_RANGE = 64;
    private static final double START_RANGE = 20;
    /** A participant is inside, and gets credit, within this many blocks. */
    private static final double INSIDE_RANGE = 48;
    private static final int RESET_TICKS = 30 * 20;
    /** A player who never closes the dialogue does not hold the fight up for longer than this. */
    private static final int LONGEST_WAIT_TICKS = 10 * 20;
    private static final int PAUSE_AFTER_TICKS = 5 * 20;

    private static final Map<Identifier, Type> TYPES = new HashMap<>();
    private static final Map<Identifier, Encounter> ACTIVE = new HashMap<>();
    private static final Map<Identifier, Integer> PAUSED = new HashMap<>();

    static {
        register("sense_lesson", SenseLesson.FINDS, SenseLesson::new);
        register("goku_spar", GokuSpar.HITS, GokuSpar::new);
        register("bear_thief", 0, BearFight::new);
        register("nimbus_rings", 5, NimbusRings::new);
        ChapterFights.register();
        register("milk_round", MilkRound.STOPS, MilkRound::new);
        register("ploughing", Ploughing.TILES, Ploughing::new);
        SparFight.register();
        ChapterTwoScenes.register();
        ChapterTwoTasks.register();
        RingFight.register();
        scene("first_kamehameha", ChapterScene::mountain);
        scene("theft", ChapterScene::theft);
        scene("shenron", ChapterScene::wish);
    }

    @FunctionalInterface
    public interface Factory {
        Encounter create(ServerLevel level, Identifier site, BlockPos middle);
    }

    /**
     * @param goal  what the tracker counts up to, or 0 if it counts nothing
     * @param scene something to watch, which can be skipped by holding Sneak
     */
    public record Type(int goal, Factory factory, boolean scene) {
        public Type(int goal, Factory factory) {
            this(goal, factory, false);
        }
    }

    private Encounters() {
    }

    private static void register(String path, int goal, Factory factory) {
        register(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, path), new Type(goal, factory));
    }

    private static void scene(String path, Factory factory) {
        register(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, path), new Type(0, factory, true));
    }

    public static boolean isScene(Identifier id) {
        Type type = TYPES.get(id);
        return type != null && type.scene();
    }

    /** The player asked to skip what they are watching. */
    public static void skip(ServerPlayer player) {
        ACTIVE.forEach((id, encounter) -> {
            if (encounter.running && isWithin(player, encounter.middle, INSIDE_RANGE)
                    && Story.isOnEncounter(player, id)) {
                encounter.skip(player);
            }
        });
    }

    /** For addons too. Call it while the game loads, on both sides. IDs are permanent once released. */
    public static void register(Identifier id, Type type) {
        TYPES.put(id, type);
    }

    /** One outside the story, for {@link ImageTraining} to run. */
    static Encounter create(Identifier id, ServerLevel level, BlockPos middle) {
        return TYPES.get(id).factory().create(level, ImageTraining.MIND.identifier(), middle);
    }

    public static int goal(Identifier id) {
        Type type = TYPES.get(id);
        return type == null ? 0 : type.goal();
    }

    /** Called for each player near an encounter that is their current step, or the one after it. */
    public static void prepare(ServerPlayer player, Identifier id, Identifier site, BlockPos middle) {
        Type type = TYPES.get(id);
        if (type != null && !ACTIVE.containsKey(id) && !PAUSED.containsKey(id) && isWithin(player, middle, STAGE_RANGE)) {
            ACTIVE.put(id, type.factory().create(player.level(), site, middle));
        }
    }

    public static void tick(MinecraftServer server) {
        PAUSED.replaceAll((id, ticks) -> ticks - 1);
        PAUSED.values().removeIf(ticks -> ticks <= 0);
        for (var entry : List.copyOf(ACTIVE.entrySet())) {
            Identifier id = entry.getKey();
            Encounter encounter = entry.getValue();
            var inside = participants(server, id, encounter);
            if (inside.isEmpty()) {
                idle(server, id, encounter);
                continue;
            }
            encounter.emptyTicks = 0;
            if (!encounter.running) {
                stage(encounter, inside);
                continue;
            }
            encounter.runningTicks++;
            encounter.fight(inside);
            inside.forEach(player -> Story.showEncounterCount(player, id, encounter.count));
            if (encounter.succeeded) {
                finish(id, encounter, true);
                PAUSED.put(id, PAUSE_AFTER_TICKS);
                inside.forEach(player -> {
                    Challenges.won(player, id, encounter.runningTicks);
                    Story.encounterWon(player, id);
                });
            }
        }
    }

    private static List<ServerPlayer> participants(MinecraftServer server, Identifier id, Encounter encounter) {
        return server.getPlayerList().getPlayers().stream()
                .filter(player -> isWithin(player, encounter.middle, INSIDE_RANGE) && Story.isOnEncounter(player, id))
                .toList();
    }

    private static void stage(Encounter encounter, List<ServerPlayer> inside) {
        encounter.stage();
        boolean close = inside.stream().anyMatch(player -> isWithin(player, encounter.middle, START_RANGE));
        if (!close) {
            encounter.waitingTicks = 0;
        } else if (inside.stream().noneMatch(Story::isListening)
                || ++encounter.waitingTicks > LONGEST_WAIT_TICKS) {
            encounter.running = true;
            encounter.begin();
        }
    }

    private static void idle(MinecraftServer server, Identifier id, Encounter encounter) {
        encounter.pause();
        // Before the fight, someone on the step before it may be walking up. The scene is already set for them.
        if (!encounter.running && server.getPlayerList().getPlayers().stream()
                .anyMatch(player -> isWithin(player, encounter.middle, STAGE_RANGE))) {
            encounter.stage();
        }
        if (++encounter.emptyTicks >= RESET_TICKS || encounter.over) {
            finish(id, encounter, false);
        }
    }

    private static void finish(Identifier id, Encounter encounter, boolean won) {
        ACTIVE.remove(id);
        encounter.end(won);
    }

    /** Whether a player is inside an encounter that is going on, and there for it. */
    static boolean takesPart(ServerPlayer player, Encounter encounter) {
        return ACTIVE.entrySet().stream().anyMatch(entry -> entry.getValue() == encounter
                && Story.isOnEncounter(player, entry.getKey())) && isWithin(player, encounter.middle, INSIDE_RANGE);
    }

    /** The running encounter of this kind that a player takes part in, if any. */
    static <T extends Encounter> java.util.Optional<T> of(ServerPlayer player, Class<T> kind) {
        return ACTIVE.values().stream().filter(kind::isInstance).map(kind::cast)
                .filter(encounter -> encounter.running && takesPart(player, encounter)).findFirst();
    }

    private static boolean isWithin(ServerPlayer player, BlockPos middle, double range) {
        return player.level().dimension() == Level.OVERWORLD && player.isAlive()
                && !player.isSpectator() && player.distanceToSqr(middle.getCenter()) <= range * range;
    }

    /** A player hit a friendly character. Only a running encounter that player takes part in cares. */
    public static boolean struck(StoryNpc npc, ServerPlayer player) {
        for (var entry : ACTIVE.entrySet()) {
            Encounter encounter = entry.getValue();
            if (encounter.running && !encounter.succeeded && encounter.site.equals(npc.site())
                    && Story.isOnEncounter(player, entry.getKey())) {
                return encounter.struck(npc, player);
            }
        }
        return false;
    }

    public static void clear() {
        ACTIVE.values().forEach(encounter -> encounter.end(false));
        ACTIVE.clear();
        PAUSED.clear();
    }
}
