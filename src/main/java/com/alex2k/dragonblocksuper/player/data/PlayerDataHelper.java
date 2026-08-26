package com.alex2k.dragonblocksuper.player.data;

import net.minecraft.world.entity.player.Player;

public class PlayerDataHelper {

    public static PlayerData get(Player player) {
        return player.getData(ModAttachments.PLAYER_DATA);
    }

    public static int getLevel(Player player) {
        return get(player).getLevel();
    }

    public static void setLevel(Player player, int level) {
        get(player).setLevel(level);
    }



}