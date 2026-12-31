package com.alex2k.dragonblocksuper.player.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record CharacterAppearance(boolean created, String hairStyle, int hairColor, int auraColor) {
    public static final String SPIKY_HAIR = "spiky";
    public static final int DEFAULT_HAIR_COLOR = HairColor.BLACK.rgb();
    public static final int DEFAULT_AURA_COLOR = 0x3F9DFF;
    public static final CharacterAppearance DEFAULT =
            new CharacterAppearance(false, SPIKY_HAIR, DEFAULT_HAIR_COLOR, DEFAULT_AURA_COLOR);

    public static final MapCodec<CharacterAppearance> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.BOOL.fieldOf("created").forGetter(CharacterAppearance::created),
                    Codec.STRING.optionalFieldOf("hair_style", SPIKY_HAIR).forGetter(CharacterAppearance::hairStyle),
                    Codec.INT.optionalFieldOf("hair_color", DEFAULT_HAIR_COLOR).forGetter(CharacterAppearance::hairColor),
                    Codec.INT.optionalFieldOf("aura_color", DEFAULT_AURA_COLOR).forGetter(CharacterAppearance::auraColor)
            ).apply(instance, CharacterAppearance::new));

    public static final StreamCodec<ByteBuf, CharacterAppearance> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, CharacterAppearance::created,
            ByteBufCodecs.STRING_UTF8, CharacterAppearance::hairStyle,
            ByteBufCodecs.INT, CharacterAppearance::hairColor,
            ByteBufCodecs.INT, CharacterAppearance::auraColor,
            CharacterAppearance::new);
}
