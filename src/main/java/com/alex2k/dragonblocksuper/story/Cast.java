package com.alex2k.dragonblocksuper.story;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.resources.Identifier;

/**
 * Who stands where at which point of the story. Players are often at different points, so every copy of a character is
 * there only for those it is meant for. Server and client ask the same questions here.
 *
 * <p>A point is the number of a Chapter 2 quest times ten, plus its step. {@link #BEFORE} comes first, {@link #AFTER} last.
 */
public final class Cast {
    private static final int BEFORE = 0;
    private static final int AFTER = 100;
    private static final int EVER = 999;
    /** Goku wears the Turtle School's clothes from here, and Krillin too. */
    private static final int IN_GI = 22;
    private static final int SHELLS_ON = 41;
    private static final int SHELLS_OFF = 45;
    private static final int TAIL_BACK = 65;
    private static final List<String> QUESTS = List.of("new_student", "marked_stone", "before_sunrise", "eight_months",
            "papaya_island", "final_eight", "semifinals", "the_final", "big_dinner");

    private record Key(Identifier site, Identifier npc) {
    }

    /** From one point to another, both included, in pairs. */
    private static final Map<Key, int[]> TIMES = new HashMap<>();

    static {
        put(StorySites.HOUSE, "goku", 11, 12, 15, 21);
        put(StorySites.HOUSE, "kid_krillin", 12, 12, 15, 21, AFTER, EVER);
        put(StorySites.HOUSE, "launch", 15, 21, AFTER, EVER);
        put(StorySites.TRAINING_ISLAND, "master_roshi", 22, 43, 45, 46);
        put(StorySites.TRAINING_ISLAND, "goku", 22, 43, 45, 46);
        put(StorySites.TRAINING_ISLAND, "kid_krillin", 22, 43, 45, 46);
        put(StorySites.TRAINING_ISLAND, "launch", 22, 46, 93, 95);
        for (String who : List.of("master_roshi", "goku", "kid_krillin")) {
            put(StorySites.ISLAND_BOULDER, who, 44, 44);
            put(StorySites.ISLAND_BEACH, who, 93, 95);
        }
        put(StorySites.PAPAYA_ISLAND, "announcer", 51, EVER);
        put(StorySites.PAPAYA_ISLAND, "goku", 51, 91);
        put(StorySites.PAPAYA_ISLAND, "kid_krillin", 51, 51, 56, 91);
        for (String who : List.of("yamcha", "bulma", "puar", "oolong")) {
            put(StorySites.PAPAYA_ISLAND, who, 56, 91);
        }
        put(StorySites.PAPAYA_ISLAND, "jackie_chun", 61, 84);
        put(StorySites.PAPAYA_ISLAND, "nam", 61, 81);
        put(StorySites.PAPAYA_ISLAND, "master_roshi", 91, 91);
        put(StorySites.ARENA_HALL, "kid_krillin", 52, 55);
        put(StorySites.ARENA_HALL, "jade", 52, 53);
        put(StorySites.ARENA_HALL, "wine", 52, 54);
        put(StorySites.ARENA_HALL, "ivory", 52, 55);
    }

    private Cast() {
    }

    private static void put(Identifier site, String npc, int... times) {
        TIMES.put(new Key(site, StorySites.id(npc)), times);
    }

    /** Whether a character at a site is there for someone with this progress. */
    public static boolean isHere(Identifier site, Identifier npc, StoryProgress progress,
                                 Function<Identifier, Optional<Quest>> quests) {
        if (StorySites.CELL.equals(site) || StorySites.YARD.equals(site)) {
            return Story.isPastApe(progress, quests.apply(Story.FINALE)) == StorySites.YARD.equals(site);
        }
        int[] times = TIMES.get(new Key(site, npc));
        if (times == null) {
            return true;
        }
        int now = point(progress, quests);
        for (int i = 0; i < times.length; i += 2) {
            if (now >= times[i] && now <= times[i + 1]) {
                return true;
            }
        }
        return false;
    }

    /** Whether somebody may be there for some players and not for others. */
    static boolean isPersonal(Identifier site, Identifier npc) {
        return StorySites.YARD.equals(site) || TIMES.containsKey(new Key(site, npc));
    }

    /** What a character wears for someone with this progress, if that is not what they always wear. */
    public static Optional<String> look(Identifier site, Identifier npc, StoryProgress progress,
                                        Function<Identifier, Optional<Quest>> quests) {
        if (StorySites.YARD.equals(site) && npc.equals(StorySites.id("goku"))) {
            return Optional.of("child_goku_no_tail");
        }
        if (!TIMES.containsKey(new Key(site, npc))) {
            return Optional.empty();
        }
        int now = point(progress, quests);
        return Optional.ofNullable(switch (npc.getPath()) {
            case "goku" -> now < IN_GI ? "child_goku_no_tail" : now < TAIL_BACK ? "child_goku_training" : "child_goku_training_tail";
            case "kid_krillin" -> now < IN_GI ? "kid_krillin_monk" : "kid_krillin_gi";
            case "master_roshi" -> StorySites.PAPAYA_ISLAND.equals(site) ? null : "teacher";
            default -> null;
        });
    }

    /** Whether Goku and Krillin carry their turtle shells. */
    public static boolean wearsShell(StoryProgress progress, Function<Identifier, Optional<Quest>> quests) {
        int now = point(progress, quests);
        return now >= SHELLS_ON && now < SHELLS_OFF;
    }

    /** Where this progress is in Chapter 2. Steps an addon put in count as the one before them. */
    static int point(StoryProgress progress, Function<Identifier, Optional<Quest>> quests) {
        var current = progress.quest().orElse(null);
        for (int i = QUESTS.size() - 1; i >= 0; i--) {
            Identifier quest = StorySites.id("ch2/" + QUESTS.get(i));
            if (quest.equals(current)) {
                return 10 * (i + 1) + step(progress, quests.apply(quest));
            }
            if (progress.completed().contains(quest)) {
                return i == QUESTS.size() - 1 ? AFTER : 10 * (i + 2) + 1;
            }
        }
        return BEFORE;
    }

    private static int step(StoryProgress progress, Optional<Quest> quest) {
        if (quest.isPresent()) {
            var steps = quest.get().steps();
            for (int i = Math.min(progress.step(), steps.size() - 1); i >= 0; i--) {
                String name = steps.get(i).name();
                if (name.matches("step[1-9]")) {
                    return name.charAt(4) - '0';
                }
            }
        }
        return 1;
    }
}
