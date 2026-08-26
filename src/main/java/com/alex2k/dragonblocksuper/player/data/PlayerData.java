package com.alex2k.dragonblocksuper.player.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public class PlayerData {

    public static final MapCodec<PlayerData> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Race.CODEC.fieldOf("race").forGetter(PlayerData::getRace),
                    Attributes.CODEC.fieldOf("attributes").forGetter(PlayerData::getAttributes)
            ).apply(instance, PlayerData::new)
    );

    private Race race;
    private Attributes attributes;

    public PlayerData() {
        this.race = Race.HUMAN;
        this.attributes = new Attributes();
    }

    public PlayerData(Race race, Attributes attributes) {
        this.race = race;
        this.attributes = attributes;
    }

    public void copyFrom(PlayerData other) {
        this.race = other.race;
        this.attributes.copyFrom(other.attributes);
    }

    // Getters and Setters
    public int getLevel() {
        return attributes.getStrength()
                + attributes.getVitality()
                + attributes.getSpirit()
                + attributes.getAgility()
                + attributes.getControl()
                + attributes.getWillpower();
    }

    // Returns custom type Race (Remember this)
    public Race getRace() {
        return race;
    }

    public void setRace(Race race) {
        this.race = race;
    }

    // Returns custom type Attributes
    public Attributes getAttributes() {
        return attributes;
    }
}