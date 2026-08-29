package com.alex2k.dragonblocksuper.player.resource;

import com.alex2k.dragonblocksuper.player.data.PlayerData;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import net.neoforged.bus.api.SubscribeEvent;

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

}
