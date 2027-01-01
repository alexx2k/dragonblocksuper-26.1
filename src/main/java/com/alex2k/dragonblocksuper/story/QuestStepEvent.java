package com.alex2k.dragonblocksuper.story;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;

/**
 * Posted on the NeoForge event bus, on the server, when a player has finished a step of a quest and been paid for it.
 * The operator command does not post it.
 */
public final class QuestStepEvent extends Event {
    private final ServerPlayer player;
    private final Identifier quest;
    private final String step;
    private final boolean questDone;

    QuestStepEvent(ServerPlayer player, Identifier quest, String step, boolean questDone) {
        this.player = player;
        this.quest = quest;
        this.step = step;
        this.questDone = questDone;
    }

    public ServerPlayer player() {
        return player;
    }

    public Identifier quest() {
        return quest;
    }

    /** Its name, such as {@code step2}. */
    public String step() {
        return step;
    }

    /** Whether that was the last one. */
    public boolean isQuestDone() {
        return questDone;
    }
}
