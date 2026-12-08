package com.alex2k.dragonblocksuper.player.data;

import com.alex2k.dragonblocksuper.player.resource.PlayerResources;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;

public class PlayerData {

    public static final MapCodec<PlayerData> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Race.CODEC.fieldOf("race").forGetter(PlayerData::getRace),
                    Attributes.CODEC.fieldOf("attributes").forGetter(PlayerData::getAttributes),
                    Codec.INT.optionalFieldOf("training_points").forGetter(data -> Optional.of(data.trainingPoints)),
                    AttributeProgress.CODEC.codec().optionalFieldOf("attribute_progress").forGetter(data -> Optional.empty()),
                    PlayerResources.CODEC.fieldOf("resources").forGetter(PlayerData::getResources)
            ).apply(instance, (race, attributes, trainingPoints, legacyPoints, resources) ->
                    new PlayerData(race, attributes, trainingPoints.orElseGet(() -> legacyPoints.map(AttributeProgress::total).orElse(0)), resources))
    );

    private Race race;
    private Attributes attributes;
    private PlayerResources resources;
    private int trainingPoints;

    public PlayerData() {
        this.race = Race.HUMAN;
        this.attributes = new Attributes();

        this.resources = new PlayerResources(
                PlayerStatCalculator.getMaxKi(this.attributes)
        );
    }

    private PlayerData(
            Race race,
            Attributes attributes,
            int trainingPoints,
            PlayerResources resources
    ) {
        this.race = race;
        this.attributes = attributes;
        this.trainingPoints = Math.max(0, trainingPoints);
        this.resources = resources;
    }

    public void copyFrom(PlayerData other) {
        this.race = other.race;
        this.attributes.copyFrom(other.attributes);
        this.trainingPoints = other.trainingPoints;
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

    public int getTrainingPoints() {
        return trainingPoints;
    }

    public void setTrainingPoints(int trainingPoints) {
        this.trainingPoints = Math.max(0, trainingPoints);
    }
}