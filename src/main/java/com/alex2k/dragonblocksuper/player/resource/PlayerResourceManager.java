package com.alex2k.dragonblocksuper.player.resource;

import com.alex2k.dragonblocksuper.player.data.PlayerData;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;

public class PlayerResourceManager {

    public static void setKi(PlayerData data, int value) {

        int maxKi = PlayerStatCalculator.getMaxKi(data.getAttributes());

        int clampedValue = Math.max(0, Math.min(value, maxKi));

        data.getResources().setCurrentKi(clampedValue);
    }

    public static int getClampedKi(PlayerData data, int value) {

        int maxKi = PlayerStatCalculator.getMaxKi(data.getAttributes());

        int clampedValue = Math.max(0, Math.min(value, maxKi));

        return clampedValue;
    }

}
