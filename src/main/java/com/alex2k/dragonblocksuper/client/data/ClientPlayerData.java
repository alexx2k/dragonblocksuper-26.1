package com.alex2k.dragonblocksuper.client.data;

import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.alex2k.dragonblocksuper.move.MoveStats;
import com.alex2k.dragonblocksuper.move.Moves;
import com.alex2k.dragonblocksuper.move.PlayerMove;
import com.alex2k.dragonblocksuper.player.data.Race;
import com.alex2k.dragonblocksuper.player.progression.AttributeType;

public final class ClientPlayerData {

    private static int strength;
    private static int vitality;
    private static int spirit;
    private static int agility;
    private static int control;
    private static int willpower;

    private static int currentKi;
    private static int maxKi;
    private static int releasePercent;
    private static int maxReleasePercent;

    private static int trainingPoints;
    private static Race race = Race.HUMAN;

    private ClientPlayerData() {
    }

    /** Forget the previous character when leaving a world or server. */
    public static void reset() {
        set(0, 0, 0, 0, 0, 0, 0, Race.HUMAN, 0, 0, 0, 0);
    }

    public static void set(
            int strength,
            int vitality,
            int spirit,
            int agility,
            int control,
            int willpower,
            int trainingPoints,
            Race race,
            int currentKi,
            int maxKi,
            int releasePercent,
            int maxReleasePercent
    ) {
        ClientPlayerData.strength = strength;
        ClientPlayerData.vitality = vitality;
        ClientPlayerData.spirit = spirit;
        ClientPlayerData.agility = agility;
        ClientPlayerData.control = control;
        ClientPlayerData.willpower = willpower;

        ClientPlayerData.trainingPoints = trainingPoints;
        ClientPlayerData.race = race;

        ClientPlayerData.currentKi = currentKi;
        ClientPlayerData.maxKi = maxKi;
        ClientPlayerData.releasePercent = releasePercent;
        ClientPlayerData.maxReleasePercent = maxReleasePercent;
    }

    public static int getStrength() {
        return strength;
    }

    public static int getVitality() {
        return vitality;
    }

    public static int getSpirit() {
        return spirit;
    }

    public static int getAgility() {
        return agility;
    }

    public static int getControl() {
        return control;
    }

    public static int getWillpower() {
        return willpower;
    }

    public static int getCurrentKi() {
        return currentKi;
    }

    public static int getMaxKi() {
        return maxKi;
    }

    public static int getReleasePercent() {
        return releasePercent;
    }

    public static int getMaxReleasePercent() {
        return maxReleasePercent;
    }

    /** Share of the usual Ki that things cost at the current power release. */
    public static float getKiEffort() {
        return maxReleasePercent <= 0 ? 1 : PlayerStatCalculator.getKiEffort(releasePercent, maxReleasePercent);
    }

    public static int getLevel() {
        return strength
                + vitality
                + spirit
                + agility
                + control
                + willpower;
    }

    public static int getTrainingPoints() {
        return trainingPoints;
    }

    public static Race getRace() {
        return race;
    }

    public static int getAttribute(AttributeType attribute) {
        return switch (attribute) {
            case STRENGTH -> strength;
            case VITALITY -> vitality;
            case SPIRIT -> spirit;
            case AGILITY -> agility;
            case CONTROL -> control;
            case WILLPOWER -> willpower;
        };
    }

    /** What one of the local player's moves does right now, or null if its mod is gone. */
    public static MoveStats moveStats(PlayerMove own) {
        return Moves.find(own.move()).map(move -> MoveStats.of(move, own, getAttribute(AttributeType.WILLPOWER),
                getReleasePercent() / 100.0F)).orElse(null);
    }
}
