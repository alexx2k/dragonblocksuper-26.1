package com.alex2k.dragonblocksuper.story;

import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.network.PlayerDataSync;
import com.alex2k.dragonblocksuper.player.data.Journey;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.progression.AttributeProgressionService;
import com.alex2k.dragonblocksuper.player.progression.Feats;
import com.alex2k.dragonblocksuper.player.weight.TrainingWeights;
import com.alex2k.dragonblocksuper.story.encounter.Encounters;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/**
 * Fights for the fun of it: sparring at Kame House, and bosses of the story again. A player asks for one in the journal
 * and goes to its place, where it starts like any fight of the story. The first wins of a day pay Training Points, each
 * less than the one before, so they reward practice without replacing the rest of the game.
 */
public final class Challenges {
    /** Attachments cannot hold null. */
    public static final Identifier NONE = StorySites.id("none");
    public static final int PAID_WINS = 3;
    private static final int DAY = 24000;

    public enum Kind { FIGHT, SPAR, CHORE }

    /**
     * @param encounter what is fought. Also its ID
     * @param quest     the quest that has to be finished first
     * @param reward    Training Points for the first win of a day
     * @param kind      a real fight, a friendly match in which nobody is beaten for real, or work, which pays more with
     *                  a training weight on
     */
    public record Challenge(Identifier encounter, Identifier site, Identifier quest, int reward, Kind kind) {
        public Challenge(Identifier encounter, Identifier site, Identifier quest, int reward, boolean spar) {
            this(encounter, site, quest, reward, spar ? Kind.SPAR : Kind.FIGHT);
        }

        public boolean spar() {
            return kind == Kind.SPAR;
        }

        public String nameKey() {
            return "challenge." + encounter.getNamespace() + "." + encounter.getPath();
        }

        public boolean isOpen(Player player) {
            return Story.progress(player).completed().contains(quest);
        }
    }

    private static final List<Challenge> ALL = new ArrayList<>();

    static {
        own("spar_goku", StorySites.HOUSE, "turtle_hermit", 50, true);
        own("spar_yamcha", StorySites.HOUSE, "desert_bandit", 65, true);
        own("spar_roshi", StorySites.HOUSE, "full_moon", 90, true);
        own("bear_thief", StorySites.TURTLE_ROAD, "lost_turtle", 35, false);
        own("oolong", StorySites.VILLAGE, "oolong", 45, false);
        own("yamcha", StorySites.HIDEOUT, "desert_bandit", 55, false);
        own("pilaf_machine", StorySites.CASTLE, "emperors_wish", 75, false);
        own("great_ape", StorySites.CASTLE, "full_moon", 90, false);
        register(new Challenge(StorySites.id("milk_round"), StorySites.VILLAGE, StorySites.id("ch1/turtle_hermit"), 45, Kind.CHORE));
        register(new Challenge(StorySites.id("ploughing"), StorySites.CAMP, StorySites.id("ch1/turtle_hermit"), 40, Kind.CHORE));
    }

    static {
        // Chapter 2.
        register(new Challenge(StorySites.id("nam"), StorySites.ARENA_RING, StorySites.id("ch2/final_eight"), 100, Kind.FIGHT));
        register(new Challenge(StorySites.id("semi_goku"), StorySites.ARENA_RING, StorySites.id("ch2/semifinals"), 120, Kind.FIGHT));
        register(new Challenge(StorySites.id("bees"), StorySites.ISLAND_TREE, StorySites.id("ch2/before_sunrise"), 50, Kind.CHORE));
        register(new Challenge(StorySites.id("shark_swim"), StorySites.ISLAND_BEACH, StorySites.id("ch2/before_sunrise"), 55, Kind.CHORE));
    }

    static final Identifier MILK_ROUND = StorySites.id("milk_round");
    static final Identifier PLOUGHING = StorySites.id("ploughing");

    private Challenges() {
    }

    private static void own(String encounter, Identifier site, String quest, int reward, boolean spar) {
        register(new Challenge(StorySites.id(encounter), site, StorySites.id("ch1/" + quest), reward, spar));
    }

    /** For addons too. Call it while the game loads, on both sides, for an encounter registered there as well. */
    public static void register(Challenge challenge) {
        ALL.add(challenge);
    }

    public static List<Challenge> all() {
        return List.copyOf(ALL);
    }

    public static Optional<Challenge> find(Identifier encounter) {
        return ALL.stream().filter(challenge -> challenge.encounter().equals(encounter)).findFirst();
    }

    public static Optional<Challenge> current(Player player) {
        return player.getExistingData(ModAttachments.CHALLENGE).flatMap(Challenges::find);
    }

    static boolean isOn(Player player, Identifier encounter) {
        return player.getExistingData(ModAttachments.CHALLENGE).filter(encounter::equals).isPresent();
    }

    public static long day(Player player) {
        return player.level().getGameTime() / DAY;
    }

    /** What the next win would pay today, before the player's other bonuses. */
    public static int reward(Player player, Challenge challenge) {
        int paid = Journey.of(player).paid(challenge.encounter(), day(player));
        return paid >= PAID_WINS ? 0 : challenge.reward() >> paid;
    }

    /** Whether Roshi's chores are still to be done today, for someone he may ask. */
    static boolean choresWait(Player player) {
        return ALL.stream().filter(challenge -> challenge.kind() == Kind.CHORE && challenge.isOpen(player))
                .anyMatch(challenge -> Journey.of(player).paid(challenge.encounter(), day(player)) == 0);
    }

    /** The player asked for a fight, or for none. */
    public static void choose(ServerPlayer player, Identifier encounter) {
        var challenge = find(encounter).filter(found -> found.isOpen(player)).orElse(null);
        if (challenge == null || isOn(player, encounter)) {
            cancel(player);
        } else if (!Story.isOnStoryEncounter(player, encounter)) {
            player.setData(ModAttachments.CHALLENGE, encounter);
        }
    }

    public static void cancel(ServerPlayer player) {
        if (current(player).isPresent()) {
            player.setData(ModAttachments.CHALLENGE, NONE);
        }
    }

    /** About once a second. */
    static void tick(ServerPlayer player) {
        current(player).ifPresent(challenge -> StorySites.position(player.level().getServer(), challenge.site())
                .ifPresent(middle -> Encounters.prepare(player, challenge.encounter(), challenge.site(), middle)));
    }

    /** Any fight won, in the story or by choice. */
    public static void won(ServerPlayer player, Identifier encounter, int ticks) {
        var challenge = find(encounter).orElse(null);
        if (challenge == null || !Story.isOnEncounter(player, encounter)) {
            return;
        }
        var journey = Journey.of(player);
        Integer best = journey.best().get(encounter);
        int reward = reward(player, challenge);
        player.setData(ModAttachments.JOURNEY, journey.withWin(encounter, ticks));
        if (challenge.kind() == Kind.CHORE) {
            reward = Math.round(reward * TrainingWeights.training(player));
            Feats.grant(player, "chores");
        }
        if (challenge.spar()) {
            Feats.grant(player, "sparring");
            if (Journey.of(player).wins().keySet().containsAll(ALL.stream().filter(Challenge::spar)
                    .map(Challenge::encounter).toList())) {
                Feats.grant(player, "all_sparring");
            }
        }
        if (!isOn(player, encounter)) {
            return;
        }
        player.setData(ModAttachments.CHALLENGE, NONE);
        var time = Component.translatable("message.dragonblocksuper.challenge." + (best != null && ticks < best
                ? "won_best" : "won"), Component.translatable(challenge.nameKey()), time(ticks));
        player.sendSystemMessage(time);
        if (reward > 0) {
            player.setData(ModAttachments.JOURNEY, Journey.of(player).withPaid(encounter, day(player)));
            int gained = AttributeProgressionService.awardTrainingPoints(player, reward);
            PlayerDataSync.sync(player);
            player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.training_points_gained", gained));
        } else {
            player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.challenge.no_reward"));
        }
        player.level().playSound(null, player.blockPosition(), ModSounds.STORY_QUEST_DONE.get(), SoundSource.PLAYERS, 0.6F, 1.1F);
    }

    /** Beaten in a friendly match. The partner holds back the last blow. */
    public static void lost(ServerPlayer player, Component partner) {
        cancel(player);
        player.sendSystemMessage(Component.translatable("message.dragonblocksuper.challenge.lost", partner));
    }

    public static String time(int ticks) {
        int seconds = ticks / 20;
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }
}
