package com.alex2k.dragonblocksuper.player.resource;

import com.alex2k.dragonblocksuper.player.data.PlayerData;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;

public class PlayerResourceManager {

    public static void setKi(PlayerData data, int value) {

        int maxKi = PlayerStatCalculator.getMaxKi(data.getAttributes());

        int clampedValue = Math.max(0, Math.min(value, maxKi));

        data.getResources().setCurrentKi(clampedValue);
    }

    public static void addKi(PlayerData data, int value) {

        int currentKi = data.getResources().getCurrentKi();

        setKi(data, currentKi + value);
    }

    public static boolean consumeKi(PlayerData data, int amount) {

        int currentKi = data.getResources().getCurrentKi();

        if (currentKi >= amount) {
            setKi(data, currentKi - amount);
            return true;
        }

        return false;
    }

}
