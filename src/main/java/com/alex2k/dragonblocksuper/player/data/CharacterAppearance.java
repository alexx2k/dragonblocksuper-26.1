package com.alex2k.dragonblocksuper.player.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record CharacterAppearance(boolean created, String hairStyle, int hairColor, int auraColor, Look look) {
    public static final String SPIKY_HAIR = "spiky";
    public static final int DEFAULT_HAIR_COLOR = HairColor.BLACK.rgb();
    public static final int DEFAULT_AURA_COLOR = 0x3F9DFF;
    public static final CharacterAppearance DEFAULT =
            new CharacterAppearance(false, SPIKY_HAIR, DEFAULT_HAIR_COLOR, DEFAULT_AURA_COLOR, Look.NEW_CHARACTER);

    public static final MapCodec<CharacterAppearance> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Codec.BOOL.fieldOf("created").forGetter(CharacterAppearance::created),
                    Codec.STRING.optionalFieldOf("hair_style", SPIKY_HAIR).forGetter(CharacterAppearance::hairStyle),
                    Codec.INT.optionalFieldOf("hair_color", DEFAULT_HAIR_COLOR).forGetter(CharacterAppearance::hairColor),
                    Codec.INT.optionalFieldOf("aura_color", DEFAULT_AURA_COLOR).forGetter(CharacterAppearance::auraColor),
                    Look.CODEC.optionalFieldOf("look", Look.NEW_CHARACTER).forGetter(CharacterAppearance::look)
            ).apply(instance, CharacterAppearance::new));

    public static final StreamCodec<ByteBuf, CharacterAppearance> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, CharacterAppearance::created,
            ByteBufCodecs.stringUtf8(CharacterParts.MAX_NAME), CharacterAppearance::hairStyle,
            ByteBufCodecs.INT, CharacterAppearance::hairColor,
            ByteBufCodecs.INT, CharacterAppearance::auraColor,
            Look.STREAM_CODEC, CharacterAppearance::look,
            CharacterAppearance::new);

    /** For checking what a client sends. */
    public boolean isValid() {
        return CharacterParts.isHair(hairStyle) && isColor(hairColor) && isColor(auraColor) && look.isValid();
    }

    /**
     * The same check for a change to an existing character. Hair or clothes that stay as they were always pass, so a
     * character can still be changed while the addon that gave it a part is missing.
     */
    public boolean isValidAfter(CharacterAppearance current) {
        var known = hairStyle.equals(current.hairStyle()) ? withHair(SPIKY_HAIR, hairColor) : this;
        if (look.outfit().equals(current.look().outfit())) {
            known = known.withLook(look.withOutfit(Look.NEW_CHARACTER.outfit()));
        }
        return known.isValid();
    }

    static boolean isColor(int rgb) {
        return (rgb & 0xFF000000) == 0;
    }

    public CharacterAppearance withHair(String style, int color) {
        return new CharacterAppearance(created, style, color, auraColor, look);
    }

    public CharacterAppearance withAura(int color) {
        return new CharacterAppearance(created, hairStyle, hairColor, color, look);
    }

    public CharacterAppearance withLook(Look value) {
        return new CharacterAppearance(created, hairStyle, hairColor, auraColor, value);
    }

    public CharacterAppearance asCreated() {
        return new CharacterAppearance(true, hairStyle, hairColor, auraColor, look);
    }
}
