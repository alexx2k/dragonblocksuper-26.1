package com.alex2k.dragonblocksuper.player.progression;

import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatModifiers;
import net.minecraft.server.level.ServerPlayer;

public final class AttributeProgressionService {
    public static final int MAX_TRAINING_RANK = 100;
    private AttributeProgressionService() {
    }

    public static int awardTrainingPoints(ServerPlayer player, int amount) {
        var data = PlayerDataHelper.get(player);
        int previous = data.getTrainingPoints();
        int balance = (int) Math.min((long) previous + Math.max(0, amount), Integer.MAX_VALUE);
        data.setTrainingPoints(balance);
        return balance - previous;
    }

    public static long upgradeCost(int currentValue) {
        long previousUpgrades = Math.max(1, currentValue) - 1L;
        return 70 + 12 * previousUpgrades + previousUpgrades * previousUpgrades / 8;
    }

    public static boolean redeemUpgrade(ServerPlayer player, AttributeType type) {
        if (!player.isAlive() || player.isSpectator()
                || !player.getData(ModAttachments.CHARACTER_APPEARANCE).created()) {
            return false;
        }
        var data = PlayerDataHelper.get(player);
        var attributes = data.getAttributes();
        int currentValue = switch (type) {
            case STRENGTH -> attributes.getStrength();
            case VITALITY -> attributes.getVitality();
            case SPIRIT -> attributes.getSpirit();
            case AGILITY -> attributes.getAgility();
            case CONTROL -> attributes.getControl();
            case WILLPOWER -> attributes.getWillpower();
        };

        long cost = upgradeCost(currentValue);
        int balance = data.getTrainingPoints();
        if (currentValue >= MAX_TRAINING_RANK || balance < cost) {
            return false;
        }

        int upgraded = currentValue + 1;
        switch (type) {
            case STRENGTH -> attributes.setStrength(upgraded);
            case VITALITY -> attributes.setVitality(upgraded);
            case SPIRIT -> attributes.setSpirit(upgraded);
            case AGILITY -> attributes.setAgility(upgraded);
            case CONTROL -> attributes.setControl(upgraded);
            case WILLPOWER -> attributes.setWillpower(upgraded);
        }
        data.setTrainingPoints(balance - (int) cost);
        PlayerStatModifiers.apply(player);
        PlayerForms.checkProgressionUnlocks(player);
        return true;
    }
}
