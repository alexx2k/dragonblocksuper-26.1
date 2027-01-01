package com.alex2k.dragonblocksuper.party;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Questions one player asks another: in the chat, with the answers to click. */
final class Requests {
    private Requests() {
    }

    /** @param about the command under /dbs that takes the answer */
    static void ask(ServerPlayer player, Component question, String about) {
        player.sendSystemMessage(question.copy().append(" ").append(answer("accept", about, ChatFormatting.GREEN)).append(" ")
                .append(answer("decline", about, ChatFormatting.RED)));
    }

    private static Component answer(String answer, String about, ChatFormatting color) {
        return Component.translatable("party.dragonblocksuper.button." + answer).withStyle(style -> style.withColor(color)
                .withClickEvent(new ClickEvent.RunCommand("/dbs " + about + " " + answer)));
    }
}
