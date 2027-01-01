package com.alex2k.dragonblocksuper.story;

import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/**
 * What characters say when the story has nothing for them. Everyone only ever speaks for themselves. The lines have to
 * fit at any point of the story, as a character can be met early or visited much later.
 */
public final class SmallTalk {
    private static final Map<Identifier, Integer> LINES = new HashMap<>();
    /** How often each player has heard each character, so that the lines take turns. */
    private static final Map<UUID, Map<Identifier, Integer>> HEARD = new HashMap<>();

    static {
        for (String name : List.of("bulma", "goku", "turtle", "master_roshi", "child_chi_chi", "grandma", "ox_king")) {
            register(StorySites.id(name), 3);
        }
    }

    private SmallTalk() {
    }

    /** For addons too. Call it while the game loads. The texts are {@code npc.<namespace>.<path>.chat1} and so on. */
    public static void register(Identifier npc, int lines) {
        LINES.put(npc, lines);
    }

    /**
     * The text key of what this character says now: its reminder of the current quest, small talk, or the reminder of the
     * last quest it had one for. Empty if it has nothing of its own to say, as with a cloud.
     */
    static Optional<String> next(Player player, StoryNpc npc, StoryProgress progress) {
        Identifier id = npc.npcId();
        var current = progress.quest().filter(quest -> reminds(quest, id));
        if (current.isPresent()) {
            return current.map(Quest::reminderKey);
        }
        int lines = LINES.getOrDefault(id, 0);
        if (lines > 0) {
            int heard = HEARD.computeIfAbsent(player.getUUID(), ignored -> new HashMap<>()).merge(id, 1, Integer::sum);
            return Optional.of(Quest.speakerKey(id) + ".chat" + ((heard - 1) % lines + 1));
        }
        return progress.completed().reversed().stream().filter(quest -> reminds(quest, id)).findFirst().map(Quest::reminderKey);
    }

    private static boolean reminds(Identifier quest, Identifier npc) {
        return Quests.find(quest).filter(found -> found.reminder().equals(npc)).isPresent();
    }

    static void clear() {
        HEARD.clear();
    }
}
