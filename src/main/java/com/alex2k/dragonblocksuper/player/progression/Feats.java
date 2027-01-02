package com.alex2k.dragonblocksuper.player.progression;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.story.Story;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * Awards this mod's advancements. Their only criterion is "done", which nothing but this class ever meets, so the files
 * hold just the text, the icon and the order.
 */
public final class Feats {
    private static final String CRITERION = "done";
    private static final List<String> QUESTS = List.of("radar_girl", "lost_turtle", "turtle_hermit", "oolong",
            "desert_bandit", "fire_mountain", "emperors_wish", "full_moon");
    private static final List<String> SECOND = List.of("new_student", "marked_stone", "before_sunrise", "eight_months",
            "papaya_island", "final_eight", "semifinals", "the_final", "big_dinner");

    private Feats() {
    }

    public static void grant(ServerPlayer player, String name) {
        var id = Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, name);
        var advancement = player.level().getServer().getAdvancements().get(id);
        // Missing only if a data pack took it out.
        if (advancement != null && !player.getAdvancements().getOrStartProgress(advancement).isDone()) {
            player.getAdvancements().award(advancement, CRITERION);
        }
    }

    public static boolean has(ServerPlayer player, String name) {
        var advancement = player.level().getServer().getAdvancements()
                .get(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, name));
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    /** For what was already done before there were advancements, or while they were missing. */
    public static void catchUp(ServerPlayer player) {
        if (player.getData(com.alex2k.dragonblocksuper.player.data.ModAttachments.CHARACTER_APPEARANCE).created()) {
            grant(player, "root");
        }
        var completed = Story.progress(player).completed();
        catchUp(player, completed, "ch1/", QUESTS);
        catchUp(player, completed, "ch2/", SECOND);
    }

    private static void catchUp(ServerPlayer player, List<Identifier> completed, String chapter, List<String> quests) {
        for (String quest : quests) {
            if (completed.contains(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, chapter + quest))) {
                grant(player, quest);
            }
        }
    }
}
