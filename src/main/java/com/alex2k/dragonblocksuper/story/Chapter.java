package com.alex2k.dragonblocksuper.story;

import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/**
 * The chapters of this mod's story, in order. A new one is added here, together with its texts
 * {@code hud.dragonblocksuper.story.chapterN} and {@code screen.dragonblocksuper.results.chN}.
 *
 * @param finale the quest that ends it and brings up the results
 * @param opens  what the results screen lists as new, in its texts
 */
public record Chapter(int number, Identifier finale, List<String> opens) {
    private static final List<Chapter> ALL = List.of(
            new Chapter(1, StorySites.id("ch1/full_moon"), List.of("sparring", "rematches", "dragon_balls")),
            new Chapter(2, StorySites.id("ch2/big_dinner"), List.of("forms", "sparring", "training")));

    public static List<Chapter> all() {
        return ALL;
    }

    /** The last one that exists so far. Its end opens what the story cannot teach yet. */
    public static Chapter last() {
        return ALL.getLast();
    }

    public static Chapter of(int number) {
        return ALL.get(Math.clamp(number, 1, ALL.size()) - 1);
    }

    public static boolean isFinale(Identifier quest) {
        return ALL.stream().anyMatch(chapter -> chapter.finale.equals(quest));
    }

    /** The chapter a quest belongs to. Quests of addons count to the one the player is in. */
    public static Chapter of(Identifier quest, StoryProgress progress) {
        return ALL.stream().filter(chapter -> quest.getNamespace().equals(chapter.finale.getNamespace())
                && quest.getPath().startsWith("ch" + chapter.number + "/")).findFirst().orElseGet(() -> reached(progress));
    }

    /** Where a player is: the chapter of their quest, or between quests the last one they finished. */
    public static Chapter of(StoryProgress progress) {
        return progress.quest().map(quest -> of(quest, progress)).orElseGet(() -> ALL.reversed().stream()
                .filter(chapter -> progress.completed().contains(chapter.finale)).findFirst().orElse(ALL.getFirst()));
    }

    private static Chapter reached(StoryProgress progress) {
        return ALL.stream().filter(chapter -> !progress.completed().contains(chapter.finale)).findFirst().orElse(last());
    }

    public boolean isFinished(Player player) {
        return Story.progress(player).completed().contains(finale);
    }

    public String nameKey() {
        return "hud.dragonblocksuper.story.chapter" + number;
    }
}
