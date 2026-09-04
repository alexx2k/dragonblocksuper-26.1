package com.alex2k.dragonblocksuper.player.progression;

import com.alex2k.dragonblocksuper.player.data.AttributeProgress;
import com.alex2k.dragonblocksuper.player.data.Attributes;
import com.alex2k.dragonblocksuper.player.data.PlayerData;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import net.minecraft.world.entity.player.Player;

public class AttributeProgressionService {

    private AttributeProgressionService() {
    }

    public static void addXp(Player player, AttributeType type, int amount) {
        if (amount <= 0) {
            return;
        }

        PlayerData data = PlayerDataHelper.get(player);
        AttributeProgress progress = data.getAttributeProgress();

        switch (type) {
            case STRENGTH ->
                    progress.setStrengthXp(progress.getStrengthXp() + amount);

            case VITALITY ->
                    progress.setVitalityXp(progress.getVitalityXp() + amount);

            case SPIRIT ->
                    progress.setSpiritXp(progress.getSpiritXp() + amount);

            case AGILITY ->
                    progress.setAgilityXp(progress.getAgilityXp() + amount);

            case CONTROL ->
                    progress.setControlXp(progress.getControlXp() + amount);

            case WILLPOWER ->
                    progress.setWillpowerXp(progress.getWillpowerXp() + amount);
        }
    }

    public static boolean redeemUpgrade(Player player, AttributeType type) {
        PlayerData data = PlayerDataHelper.get(player);
        Attributes attributes = data.getAttributes();
        AttributeProgress progress = data.getAttributeProgress();

        int currentValue;
        int currentXp;

        switch (type) {
            case STRENGTH -> {
                currentValue = attributes.getStrength();
                currentXp = progress.getStrengthXp();
            }

            case VITALITY -> {
                currentValue = attributes.getVitality();
                currentXp = progress.getVitalityXp();
            }

            case SPIRIT -> {
                currentValue = attributes.getSpirit();
                currentXp = progress.getSpiritXp();
            }

            case AGILITY -> {
                currentValue = attributes.getAgility();
                currentXp = progress.getAgilityXp();
            }

            case CONTROL -> {
                currentValue = attributes.getControl();
                currentXp = progress.getControlXp();
            }

            case WILLPOWER -> {
                currentValue = attributes.getWillpower();
                currentXp = progress.getWillpowerXp();
            }

            default -> {
                return false;
            }
        }

        int requiredXp = AttributeXpCalculator.getRequiredXp(currentValue);

        if (currentXp < requiredXp) {
            return false;
        }

        switch (type) {
            case STRENGTH -> {
                progress.setStrengthXp(currentXp - requiredXp);
                attributes.setStrength(currentValue + 1);
            }

            case VITALITY -> {
                progress.setVitalityXp(currentXp - requiredXp);
                attributes.setVitality(currentValue + 1);
            }

            case SPIRIT -> {
                progress.setSpiritXp(currentXp - requiredXp);
                attributes.setSpirit(currentValue + 1);
            }

            case AGILITY -> {
                progress.setAgilityXp(currentXp - requiredXp);
                attributes.setAgility(currentValue + 1);
            }

            case CONTROL -> {
                progress.setControlXp(currentXp - requiredXp);
                attributes.setControl(currentValue + 1);
            }

            case WILLPOWER -> {
                progress.setWillpowerXp(currentXp - requiredXp);
                attributes.setWillpower(currentValue + 1);
            }
        }

        return true;
    }
}