package com.alex2k.dragonblocksuper.player.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public class Attributes {

    private int strength;
    private int vitality;
    private int spirit;
    private int agility;
    private int control;
    private int willpower;

    public Attributes() {
        this.strength = 1;
        this.vitality = 1;
        this.spirit = 1;
        this.agility = 1;
        this.control = 1;
        this.willpower = 1;
    }

    public static final MapCodec<Attributes> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.INT.fieldOf("strength").forGetter(Attributes::getStrength),
                    Codec.INT.fieldOf("vitality").forGetter(Attributes::getVitality),
                    Codec.INT.fieldOf("spirit").forGetter(Attributes::getSpirit),
                    Codec.INT.fieldOf("agility").forGetter(Attributes::getAgility),
                    Codec.INT.fieldOf("control").forGetter(Attributes::getControl),
                    Codec.INT.fieldOf("willpower").forGetter(Attributes::getWillpower)
            ).apply(instance, Attributes::new)
    );

    public Attributes(int strength, int vitality, int spirit, int agility, int control, int willpower) {
        this.strength = strength;
        this.vitality = vitality;
        this.spirit = spirit;
        this.agility = agility;
        this.control = control;
        this.willpower = willpower;
    }

    public void copyFrom(Attributes other) {
        this.strength = other.strength;
        this.vitality = other.vitality;
        this.spirit = other.spirit;
        this.agility = other.agility;
        this.control = other.control;
        this.willpower = other.willpower;
    }

    // Getters and Setters

    public int getStrength() {
        return strength;
    }

    public void setStrength(int strength) {
        this.strength = strength;
    }

    public int getVitality() {
        return vitality;
    }

    public void setVitality(int vitality) {
        this.vitality = vitality;
    }

    public int getSpirit() {
        return spirit;
    }

    public void setSpirit(int spirit) {
        this.spirit = spirit;
    }

    public int getAgility() {
        return agility;
    }

    public void setAgility(int agility) {
        this.agility = agility;
    }

    public int getControl() {
        return control;
    }

    public void setControl(int control) {
        this.control = control;
    }

    public int getWillpower() {
        return willpower;
    }

    public void setWillpower(int willpower) {
        this.willpower = willpower;
    }
}