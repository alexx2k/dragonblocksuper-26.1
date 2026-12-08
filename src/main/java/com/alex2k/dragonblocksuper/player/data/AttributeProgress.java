package com.alex2k.dragonblocksuper.player.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

record AttributeProgress(int strength, int vitality, int spirit, int agility, int control, int willpower) {
    // Used only to migrate saved attribute XP into a single TP balance.
    static final MapCodec<AttributeProgress> CODEC = RecordCodecBuilder.<AttributeProgress>mapCodec(instance ->
            instance.group(
                    Codec.INT.optionalFieldOf("strength_xp", 0).forGetter(AttributeProgress::strength),
                    Codec.INT.optionalFieldOf("vitality_xp", 0).forGetter(AttributeProgress::vitality),
                    Codec.INT.optionalFieldOf("spirit_xp", 0).forGetter(AttributeProgress::spirit),
                    Codec.INT.optionalFieldOf("agility_xp", 0).forGetter(AttributeProgress::agility),
                    Codec.INT.optionalFieldOf("control_xp", 0).forGetter(AttributeProgress::control),
                    Codec.INT.optionalFieldOf("willpower_xp", 0).forGetter(AttributeProgress::willpower)
            ).apply(instance, AttributeProgress::new)
    );

    int total() {
        long total = (long) Math.max(0, strength) + Math.max(0, vitality) + Math.max(0, spirit)
                + Math.max(0, agility) + Math.max(0, control) + Math.max(0, willpower);
        return (int) Math.min(total, Integer.MAX_VALUE);
    }
}
