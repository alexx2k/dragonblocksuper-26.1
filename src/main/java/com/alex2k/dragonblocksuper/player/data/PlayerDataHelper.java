package com.alex2k.dragonblocksuper.player.data;

import net.minecraft.world.entity.player.Player;

public class PlayerDataHelper {

    public static PlayerData get(Player player) {
        return player.getData(ModAttachments.PLAYER_DATA);
    }

}