package com.alex2k.dragonblocksuper.player.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

/**
 * Height and build from the character creator. Height is real: the view, the space a player takes up and everything they
 * wear follow it. It is limited so that everyone fits through a door and nobody is much harder to hit. Build only
 * changes how they look.
 *
 * @param height percent of a normal player
 * @param build  from {@link #SLIMMEST} over 0, a normal player, to {@link #STRONGEST}
 */
public record Body(int height, int build) {
    public static final int SHORTEST = 85;
    public static final int TALLEST = 110;
    public static final int SLIMMEST = -100;
    public static final int STRONGEST = 100;
    /** What a normal player measures, for showing the height in centimetres. */
    private static final int NORMAL_CENTIMETRES = 180;
    public static final Body AVERAGE = new Body(100, 0);

    public static final Codec<Body> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("height", AVERAGE.height).forGetter(Body::height),
            Codec.INT.optionalFieldOf("build", AVERAGE.build).forGetter(Body::build)
    ).apply(instance, Body::new));

    public static final StreamCodec<ByteBuf, Body> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Body::height,
            ByteBufCodecs.VAR_INT, Body::build,
            Body::new);

    public boolean isValid() {
        return height >= SHORTEST && height <= TALLEST && build >= SLIMMEST && build <= STRONGEST;
    }

    public Body withHeight(int value) {
        return new Body(value, build);
    }

    public Body withBuild(int value) {
        return new Body(height, value);
    }

    /** What a normal player's size is multiplied by. Safe for whatever a save may hold. */
    public float scale() {
        return Mth.clamp(height, SHORTEST, TALLEST) / 100.0F;
    }

    public int centimetres() {
        return Math.round(NORMAL_CENTIMETRES * scale());
    }
}
