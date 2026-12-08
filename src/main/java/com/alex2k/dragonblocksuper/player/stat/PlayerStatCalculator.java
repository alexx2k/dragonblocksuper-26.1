package com.alex2k.dragonblocksuper.player.stat;

import com.alex2k.dragonblocksuper.player.data.Attributes;

public class PlayerStatCalculator {

    public static int getMaxKi(Attributes attributes) {

        return getMaxKi(attributes.getSpirit(), attributes.getControl());
    }

    public static int getMaxKi(int spirit, int control) {
        return 100 + (spirit * 10) + (control * 5);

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