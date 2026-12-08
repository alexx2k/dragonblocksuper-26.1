package com.alex2k.dragonblocksuper.player.stat;

import com.alex2k.dragonblocksuper.player.data.Attributes;

public class PlayerStatCalculator {
    public static final int BASE_RELEASE_PERCENT = 50;
    public static final int MIN_RELEASE_PERCENT = 20;
    public static final int RELEASE_STEP = 10;

    public static int getMaxReleasePercent(int control) {
        return BASE_RELEASE_PERCENT + RELEASE_STEP * Math.min(5, pointsAboveBaseline(control) / 4);
    }

    public static double getMeleeDamageBonus(int strength) {
        return 0.36 * pointsAboveBaseline(strength);
    }

    public static double getMaxHealthBonus(int vitality) {
        double points = pointsAboveBaseline(vitality);
        return 84.0 * points / (55.0 + points);
    }

    public static double getMovementSpeedBonus(int agility) {
        double points = pointsAboveBaseline(agility);
        return 0.48 * points / (65.0 + points);
    }

    public static double getArmorBonus(int agility) {
        double points = pointsAboveBaseline(agility);
        return 8.0 * points / (55.0 + points);
    }

    public static float getKiDamageBonus(int willpower) {
        return pointsAboveBaseline(willpower) * 0.28F;
    }

    public static int getTrainingReward(int baseReward, int control) {
        int bonusPercent = 3 * Math.min(20, pointsAboveBaseline(control));
        return (int) Math.min((long) baseReward * (100 + bonusPercent) / 100, Integer.MAX_VALUE);
    }

    private static int pointsAboveBaseline(int rank) {
        return Math.max(1, rank) - 1;
    }

    public static int getMaxKi(Attributes attributes) {

        return getMaxKi(attributes.getSpirit(), attributes.getControl());
    }

    public static int getMaxKi(int spirit, int control) {
        long maxKi = 105L + 7L * pointsAboveBaseline(spirit) + 3L * pointsAboveBaseline(control);
        return (int) Math.min(maxKi, Integer.MAX_VALUE);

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

        return passiveRegen * 2 + Math.max(3, getMaxKi(attributes) / 24);
    }

}