package com.alex2k.dragonblocksuper.story.encounter;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** What is said while a scene or fight goes on. The texts are {@code scene.dragonblocksuper.<name>.<number>}. */
final class Subtitles {
    private static final int SHOWN_TICKS = 90;
    /** The overlay fades by itself after three seconds. */
    private static final int REPEAT_TICKS = 20;
    private final String key;
    private Component line;
    private int left;

    Subtitles(String name) {
        key = "scene.dragonblocksuper." + name + ".";
    }

    void say(int number) {
        line = Component.translatable(key + number + ".by").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(": ").withStyle(ChatFormatting.GOLD))
                .append(Component.translatable(key + number).withStyle(ChatFormatting.WHITE));
        left = SHOWN_TICKS;
    }

    /** Returns whether something is being said, so that hints can wait. */
    boolean tick(List<ServerPlayer> listeners) {
        if (left <= 0) {
            return false;
        }
        if (left % REPEAT_TICKS == SHOWN_TICKS % REPEAT_TICKS && left > REPEAT_TICKS) {
            listeners.forEach(player -> player.sendOverlayMessage(line));
        }
        left--;
        return true;
    }
}
