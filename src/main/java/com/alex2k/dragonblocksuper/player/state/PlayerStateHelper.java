package com.alex2k.dragonblocksuper.player.state;

import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import net.minecraft.world.entity.player.Player;

public class PlayerStateHelper {

    public static PlayerState get(Player player) {
        return player.getData(ModAttachments.PLAYER_STATE);
    }

    /** Share of the usual Ki that things cost a player at their power release. Server only. */
    public static float kiEffort(Player player) {
        return PlayerStatCalculator.getKiEffort(get(player).releasePercent(),
                PlayerStatCalculator.getMaxReleasePercent(PlayerDataHelper.get(player).getAttributes().getControl()));
    }
}
