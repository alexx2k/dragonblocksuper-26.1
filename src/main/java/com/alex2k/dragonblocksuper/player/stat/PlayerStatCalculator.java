package com.alex2k.dragonblocksuper.player.stat;

import com.alex2k.dragonblocksuper.player.data.Attributes;

public class PlayerStatCalculator {

    public static int getMaxKi(Attributes attributes) {

        int baseKi = 100;
        // calculate and return max Ki
        return baseKi + (attributes.getSpirit() * 10) + (attributes.getControl() * 5);

    }

    public static int getKiRegen(Attributes attributes) {

        int spirit = attributes.getSpirit();
        int control = attributes.getControl();

        return 1
                + (int) (Math.sqrt(spirit) * 0.5)
                + (int) (Math.sqrt(control) * 0.75);

    }

    public static int getChargingKiRegen(Attributes attributes) {
        int passiveRegen = getKiRegen(attributes);

        return passiveRegen * 4;
    }

}