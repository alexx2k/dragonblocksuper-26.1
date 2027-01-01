package com.alex2k.dragonblocksuper.player.weight;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Makes an item a training weight, as the component {@code dragonblocksuper:training_weight}. It works in any armour slot,
 * and in the slots of Curios. All three are shares, so 0.15 is 15%.
 *
 * @param trainingPoints more Training Points from fights
 * @param speed          lost walking and flying speed
 * @param damage         lost damage, of blows and Ki attacks alike
 */
public record TrainingWeight(float trainingPoints, float speed, float damage) {
    public static final TrainingWeight NONE = new TrainingWeight(0, 0, 0);

    public static final Codec<TrainingWeight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.floatRange(0, 10).fieldOf("training_points").forGetter(TrainingWeight::trainingPoints),
            Codec.floatRange(0, 0.9F).optionalFieldOf("speed", 0F).forGetter(TrainingWeight::speed),
            Codec.floatRange(0, 0.9F).optionalFieldOf("damage", 0F).forGetter(TrainingWeight::damage)
    ).apply(instance, TrainingWeight::new));

    public static final StreamCodec<ByteBuf, TrainingWeight> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, TrainingWeight::trainingPoints,
            ByteBufCodecs.FLOAT, TrainingWeight::speed,
            ByteBufCodecs.FLOAT, TrainingWeight::damage,
            TrainingWeight::new);
}
