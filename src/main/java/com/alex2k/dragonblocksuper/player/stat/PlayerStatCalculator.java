package com.alex2k.dragonblocksuper.player.stat;

import com.alex2k.dragonblocksuper.player.data.Attributes;

public class PlayerStatCalculator {

    public static int getMaxKi(Attributes attributes) {

        int baseKi = 100;
        // calculate and return max Ki
        return baseKi + (attributes.getSpirit() * 10) + (attributes.getControl() * 5);

    }
}