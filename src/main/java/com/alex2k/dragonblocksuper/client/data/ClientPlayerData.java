package com.alex2k.dragonblocksuper.client.data;

public final class ClientPlayerData {

    private static int strength;
    private static int vitality;
    private static int spirit;
    private static int agility;
    private static int control;
    private static int willpower;

    private static int currentKi;
    private static int maxKi;

    private static int strengthXp;
    private static int vitalityXp;
    private static int spiritXp;
    private static int agilityXp;
    private static int controlXp;
    private static int willpowerXp;

    private ClientPlayerData() {
    }

    public static void set(
            int strength,
            int vitality,
            int spirit,
            int agility,
            int control,
            int willpower,
            int strengthXp,
            int vitalityXp,
            int spiritXp,
            int agilityXp,
            int controlXp,
            int willpowerXp,
            int currentKi,
            int maxKi
    ) {
        ClientPlayerData.strength = strength;
        ClientPlayerData.vitality = vitality;
        ClientPlayerData.spirit = spirit;
        ClientPlayerData.agility = agility;
        ClientPlayerData.control = control;
        ClientPlayerData.willpower = willpower;

        ClientPlayerData.strengthXp = strengthXp;
        ClientPlayerData.vitalityXp = vitalityXp;
        ClientPlayerData.spiritXp = spiritXp;
        ClientPlayerData.agilityXp = agilityXp;
        ClientPlayerData.controlXp = controlXp;
        ClientPlayerData.willpowerXp = willpowerXp;

        ClientPlayerData.currentKi = currentKi;
        ClientPlayerData.maxKi = maxKi;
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

    public static int getLevel() {
        return strength
                + vitality
                + spirit
                + agility
                + control
                + willpower;
    }

    public static int getStrengthXp() {
        return strengthXp;
    }

    public static int getVitalityXp() {
        return vitalityXp;
    }

    public static int getSpiritXp() {
        return spiritXp;
    }

    public static int getAgilityXp() {
        return agilityXp;
    }

    public static int getControlXp() {
        return controlXp;
    }

    public static int getWillpowerXp() {
        return willpowerXp;
    }
}