package com.alex2k.dragonblocksuper.player.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public class PlayerData {

    public static final MapCodec<PlayerData> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.INT.fieldOf("level").forGetter(PlayerData::getLevel),
                    Race.CODEC.fieldOf("race").forGetter(PlayerData::getRace),
                    Attributes.CODEC.fieldOf("attributes").forGetter(PlayerData::getAttributes)
            ).apply(instance, PlayerData::new)
    );

    private int level;
    private Race race;
    private Attributes attributes;

    public PlayerData() {
        this.level = 1;
        this.race = Race.HUMAN;
        this.attributes = new Attributes();
    }

    public PlayerData(int level, Race race, Attributes attributes) {
        this.level = level;
        this.race = race;
        this.attributes = attributes;
    }



    public void copyFrom(PlayerData other) {
        this.level = other.level;
        this.race = other.race;
        this.attributes = other.attributes;
    }

    // Getters and Setters
    public int getLevel() {
        return level;
    }

    public void setLevel(int level) {
        this.level = level;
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

    public void setAttributes(Attributes attributes) {
        this.attributes = attributes;
    }
}