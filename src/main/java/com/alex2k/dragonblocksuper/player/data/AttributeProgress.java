package com.alex2k.dragonblocksuper.player.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public class AttributeProgress {

    private int strengthXp;
    private int vitalityXp;
    private int spiritXp;
    private int agilityXp;
    private int controlXp;
    private int willpowerXp;

    public AttributeProgress() {
        this(0, 0, 0, 0, 0, 0);
    }

    public AttributeProgress(
            int strengthXp,
            int vitalityXp,
            int spiritXp,
            int agilityXp,
            int controlXp,
            int willpowerXp
    ) {
        this.strengthXp = strengthXp;
        this.vitalityXp = vitalityXp;
        this.spiritXp = spiritXp;
        this.agilityXp = agilityXp;
        this.controlXp = controlXp;
        this.willpowerXp = willpowerXp;
    }

    public static final MapCodec<AttributeProgress> CODEC =
            RecordCodecBuilder.mapCodec(instance ->
                    instance.group(
                            Codec.INT.fieldOf("strength_xp")
                                    .forGetter(AttributeProgress::getStrengthXp),

                            Codec.INT.fieldOf("vitality_xp")
                                    .forGetter(AttributeProgress::getVitalityXp),

                            Codec.INT.fieldOf("spirit_xp")
                                    .forGetter(AttributeProgress::getSpiritXp),

                            Codec.INT.fieldOf("agility_xp")
                                    .forGetter(AttributeProgress::getAgilityXp),

                            Codec.INT.fieldOf("control_xp")
                                    .forGetter(AttributeProgress::getControlXp),

                            Codec.INT.fieldOf("willpower_xp")
                                    .forGetter(AttributeProgress::getWillpowerXp)
                    ).apply(instance, AttributeProgress::new)
            );

    public void copyFrom(AttributeProgress other) {
        this.strengthXp = other.strengthXp;
        this.vitalityXp = other.vitalityXp;
        this.spiritXp = other.spiritXp;
        this.agilityXp = other.agilityXp;
        this.controlXp = other.controlXp;
        this.willpowerXp = other.willpowerXp;
    }

    public int getStrengthXp() {
        return strengthXp;
    }

    public void setStrengthXp(int strengthXp) {
        this.strengthXp = strengthXp;
    }

    public int getVitalityXp() {
        return vitalityXp;
    }

    public void setVitalityXp(int vitalityXp) {
        this.vitalityXp = vitalityXp;
    }

    public int getSpiritXp() {
        return spiritXp;
    }

    public void setSpiritXp(int spiritXp) {
        this.spiritXp = spiritXp;
    }

    public int getAgilityXp() {
        return agilityXp;
    }

    public void setAgilityXp(int agilityXp) {
        this.agilityXp = agilityXp;
    }

    public int getControlXp() {
        return controlXp;
    }

    public void setControlXp(int controlXp) {
        this.controlXp = controlXp;
    }

    public int getWillpowerXp() {
        return willpowerXp;
    }

    public void setWillpowerXp(int willpowerXp) {
        this.willpowerXp = willpowerXp;
    }
}