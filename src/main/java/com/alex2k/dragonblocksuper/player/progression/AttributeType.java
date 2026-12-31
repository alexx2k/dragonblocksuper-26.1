package com.alex2k.dragonblocksuper.player.progression;

import com.alex2k.dragonblocksuper.player.data.Attributes;
import java.util.Locale;

public enum AttributeType {
    STRENGTH,
    VITALITY,
    SPIRIT,
    AGILITY,
    CONTROL,
    WILLPOWER;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String translationKey() {
        return "screen.dragonblocksuper.profile.attribute." + id();
    }

    public int get(Attributes attributes) {
        return switch (this) {
            case STRENGTH -> attributes.getStrength();
            case VITALITY -> attributes.getVitality();
            case SPIRIT -> attributes.getSpirit();
            case AGILITY -> attributes.getAgility();
            case CONTROL -> attributes.getControl();
            case WILLPOWER -> attributes.getWillpower();
        };
    }

    public void set(Attributes attributes, int value) {
        switch (this) {
            case STRENGTH -> attributes.setStrength(value);
            case VITALITY -> attributes.setVitality(value);
            case SPIRIT -> attributes.setSpirit(value);
            case AGILITY -> attributes.setAgility(value);
            case CONTROL -> attributes.setControl(value);
            case WILLPOWER -> attributes.setWillpower(value);
        }
    }
}
