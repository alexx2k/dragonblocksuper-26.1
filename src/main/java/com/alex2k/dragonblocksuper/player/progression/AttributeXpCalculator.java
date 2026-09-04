package com.alex2k.dragonblocksuper.player.progression;

public class AttributeXpCalculator {

    private AttributeXpCalculator() {
    }

    public static int getRequiredXp(int currentAttributeValue) {
        return 100 + ((currentAttributeValue - 1) * 25);
    }
}