package com.alex2k.dragonblocksuper.player.data;

import com.alex2k.dragonblocksuper.player.resource.PlayerResources;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public class PlayerData {

    public static final MapCodec<PlayerData> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Race.CODEC.fieldOf("race").forGetter(PlayerData::getRace),
                    Attributes.CODEC.fieldOf("attributes").forGetter(PlayerData::getAttributes),
                    AttributeProgress.CODEC.fieldOf("attribute_progress").forGetter(PlayerData::getAttributeProgress),
                    PlayerResources.CODEC.fieldOf("resources").forGetter(PlayerData::getResources)
            ).apply(instance, PlayerData::new)
    );

    private Race race;
    private Attributes attributes;
    private PlayerResources resources;
    private AttributeProgress attributeProgress;

    public PlayerData() {
        this.race = Race.HUMAN;
        this.attributes = new Attributes();
        this.attributeProgress = new AttributeProgress();

        this.resources = new PlayerResources(
                PlayerStatCalculator.getMaxKi(this.attributes)
        );
    }

    public PlayerData(
            Race race,
            Attributes attributes,
            AttributeProgress attributeProgress,
            PlayerResources resources
    ) {
        this.race = race;
        this.attributes = attributes;
        this.attributeProgress = attributeProgress;
        this.resources = resources;
    }

    public void copyFrom(PlayerData other) {
        this.race = other.race;
        this.attributes.copyFrom(other.attributes);
        this.attributeProgress.copyFrom(other.attributeProgress);
        this.resources.copyFrom(other.resources);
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

    public PlayerResources getResources() {
        return resources;
    }

    public AttributeProgress getAttributeProgress() {return attributeProgress;}
}