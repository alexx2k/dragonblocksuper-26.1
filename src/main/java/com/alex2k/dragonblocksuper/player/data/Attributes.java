package com.alex2k.dragonblocksuper.player.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public class Attributes {

    private int strength;
    private int vitality;
    private int spirit;

    public Attributes() {
        this.strength = 1;
        this.vitality = 1;
        this.spirit = 1;
    }

    public static final MapCodec<Attributes> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.INT.fieldOf("strength").forGetter(Attributes::getStrength),
                    Codec.INT.fieldOf("vitality").forGetter(Attributes::getVitality),
                    Codec.INT.fieldOf("spirit").forGetter(Attributes::getSpirit)
            ).apply(instance, Attributes::new)
    );

    public Attributes(int strength, int vitality, int spirit) {
        this.strength = strength;
        this.vitality = vitality;
        this.spirit = spirit;
    }

    public void copyFrom(Attributes other) {
        this.strength = other.strength;
        this.vitality = other.vitality;
        this.spirit = other.spirit;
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
}