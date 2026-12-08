package com.alex2k.dragonblocksuper.player.resource;

import com.alex2k.dragonblocksuper.network.PlayerDataSync;
import com.alex2k.dragonblocksuper.player.data.PlayerData;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import net.minecraft.server.level.ServerPlayer;

public class PlayerResourceManager {

    public static void setKi(PlayerData data, int value) {

        int maxKi = PlayerStatCalculator.getMaxKi(data.getAttributes());

        int clampedValue = Math.max(0, Math.min(value, maxKi));

        data.getResources().setCurrentKi(clampedValue);
    }

    public static void addKi(PlayerData data, int value) {

        int currentKi = data.getResources().getCurrentKi();

        setKi(data, (int) Math.clamp((long) currentKi + value, 0L, Integer.MAX_VALUE));
    }

    public static boolean consumeKi(ServerPlayer player, int amount) {

        PlayerData data = PlayerDataHelper.get(player);
        int currentKi = data.getResources().getCurrentKi();

        if (currentKi < amount) {
            return false;

        }

        setKi(data, currentKi - amount);
        PlayerDataSync.sync(player);

        return true;
    }

}
