package com.alex2k.dragonblocksuper.player.state;

import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import net.minecraft.world.entity.player.Player;

public class PlayerStateHelper {

    public static PlayerState get(Player player) {
        return player.getData(ModAttachments.PLAYER_STATE);
    }
}