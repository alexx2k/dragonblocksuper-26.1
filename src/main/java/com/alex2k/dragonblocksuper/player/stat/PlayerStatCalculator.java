package com.alex2k.dragonblocksuper.player.stat;

import com.alex2k.dragonblocksuper.player.data.Attributes;
import com.alex2k.dragonblocksuper.player.dodge.Dodge;
import com.alex2k.dragonblocksuper.player.flight.Flight;
import com.alex2k.dragonblocksuper.player.guard.Guard;

public class PlayerStatCalculator {
    public static final int BASE_RELEASE_PERCENT = 50;
    public static final int MIN_RELEASE_PERCENT = 20;
    public static final int RELEASE_STEP = 10;
    private static final float MELEE_RELEASE = 0.4F;
    private static final float MOST_KI_SAVED = 0.5F;
    private static final float TRAINED_FLIGHT_COST = 0.25F;

    public static int getMaxReleasePercent(int control) {
        return BASE_RELEASE_PERCENT + RELEASE_STEP * Math.min(5, pointsAboveBaseline(control) / 4);
    }

    public static double getMeleeDamageBonus(int strength) {
        return 0.36 * pointsAboveBaseline(strength);
    }

    /** What power release does to a whole blow, fist or weapon: nothing at the normal 50%, up to a fifth more at full. */
    public static float getMeleeReleaseFactor(float release) {
        return 1 + MELEE_RELEASE * (release - BASE_RELEASE_PERCENT / 100.0F);
    }

    /** What trained Strength adds to a blow at this power release. */
    public static double getMeleeDamageBonus(int strength, float release) {
        return getMeleeDamageBonus(strength) * release * getMeleeReleaseFactor(release);
    }

    /**
     * What using Ki costs at this power release, as a share of the usual: all of it at the player's own limit, and less
     * the more they hold back. Ki attacks are not meant here, as they already cost what their damage is worth.
     */
    public static float getKiEffort(int releasePercent, int limit) {
        return 1 - MOST_KI_SAVED * (1 - Math.clamp(releasePercent / (float) limit, 0, 1));
    }

    public static double getMaxHealthBonus(int vitality) {
        double points = pointsAboveBaseline(vitality);
        return 84.0 * points / (55.0 + points);
    }

    public static double getMovementSpeedBonus(int agility) {
        double points = pointsAboveBaseline(agility);
        return 0.48 * points / (65.0 + points);
    }

    /** Vanilla flying speed is 0.05. Sprinting doubles whatever this returns. */
    public static float getFlightSpeed(int agility) {
        float points = pointsAboveBaseline(agility);
        return 0.045F * (1.0F + points / (40.0F + points)) * Flight.SPEED.value();
    }

    /**
     * Ki per second in the air. The cost is a share of a new fighter's Ki. What training adds counts only a quarter, so
     * more Ki means longer flights.
     */
    public static float getFlightDrain(int maxKi, boolean sprinting, float effort) {
        float share = (sprinting ? Flight.SPRINT_KI_COST : Flight.KI_COST).value();
        int untrained = getMaxKi(1, 1);
        return effort * share * (untrained + Math.max(0, maxKi - untrained) * TRAINED_FLIGHT_COST);
    }

    /**
     * Ki for the damage a block kept off, measured against the player's own health and Ki. Blocking a whole guard's worth
     * takes a quarter of maximum Ki, unless an edit says otherwise.
     */
    public static int getGuardCost(float prevented, float maxHealth, int maxKi, float effort) {
        if (Guard.KI_COST.value() <= 0 || prevented <= 0) {
            return 0;
        }
        double share = prevented / (Math.max(1, maxHealth) * Guard.REDUCTION.value() / 100.0);
        return Math.max(1, (int) Math.round(maxKi * Guard.KI_COST.value() * share * effort));
    }

    /** Damage of a Ki attack before any form boost. */
    public static float getKiDamage(float baseDamage, int willpower, float release) {
        return baseDamage * (0.6F + 0.4F * release) + getKiDamageBonus(willpower) * release;
    }

    /**
     * A Ki attack costs more the harder it hits, so attacks stay worth their Ki at every level and holding back saves
     * some. The listed cost is for a new fighter at normal release.
     */
    public static int getKiAttackCost(int listedCost, float baseDamage, int willpower, float release) {
        if (listedCost == 0 || baseDamage <= 0) {
            return listedCost;
        }
        double strength = getKiDamage(baseDamage, willpower, release)
                / getKiDamage(baseDamage, 1, BASE_RELEASE_PERCENT / 100.0F);
        return (int) Math.clamp(Math.round(listedCost * strength), 1L, (long) Integer.MAX_VALUE);
    }

    public static int getDodgeCost(int maxKi, float effort) {
        return Math.round(effort * Math.max(Dodge.KI_COST.value() * 125, maxKi * Dodge.KI_COST.value()));
    }

    /** Ki needed to take off again after running out. */
    public static int getFlightTakeoffKi(int maxKi) {
        return Math.max(1, maxKi / 10);
    }

    public static double getArmorBonus(int agility) {
        double points = pointsAboveBaseline(agility);
        return 8.0 * points / (55.0 + points);
    }

    public static float getKiDamageBonus(int willpower) {
        return pointsAboveBaseline(willpower) * 0.28F;
    }

    public static int getTrainingReward(int baseReward, int control) {
        return (int) Math.min((long) baseReward * (100 + getTrainingBonusPercent(control)) / 100, Integer.MAX_VALUE);
    }

    public static int getTrainingBonusPercent(int control) {
        return 3 * Math.min(20, pointsAboveBaseline(control));
    }

    private static int pointsAboveBaseline(int rank) {
        return Math.max(1, rank) - 1;
    }

    public static int getMaxKi(Attributes attributes) {

        return getMaxKi(attributes.getSpirit(), attributes.getControl());
    }

    /**
     * Grows about as fast as attacks get more expensive, so a full bar is 15 blasts at first and about 20 later. The first
     * ranks of Spirit give the most: 16 Ki, falling to 10.
     */
    public static int getMaxKi(int spirit, int control) {
        double points = pointsAboveBaseline(spirit);
        double maxKi = 120 + 10 * points + 80 * points / (12 + points) + 4.0 * pointsAboveBaseline(control);
        return (int) Math.min(Math.round(maxKi), Integer.MAX_VALUE);
    }

    /** Ki per second at rest. From empty to full takes 40 seconds, and Control brings that toward 28. */
    public static double getKiRegen(Attributes attributes) {
        return getMaxKi(attributes) * trained(attributes.getControl(), 1 / 40.0, 1 / 28.0);
    }

    /** Ki per second once a charge has built up: 5.5 seconds from empty to full, and Control brings that toward 4. */
    public static double getChargingKiRegen(Attributes attributes) {
        return getMaxKi(attributes) * trained(attributes.getControl(), 0.18, 0.25);
    }

    /** Rises from the first value toward the second, halfway at 50 ranks. */
    private static double trained(int rank, double start, double limit) {
        double points = pointsAboveBaseline(rank);
        return start + (limit - start) * points / (50.0 + points);
    }
}
