package com.alex2k.dragonblocksuper.player.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The body, face and clothes from the character creator. They fully replace the player's Minecraft skin. Colours are RGB. The names are saved with characters, so
 * they never change. Each has a picture in {@code textures/entity/player/look/}.
 *
 * @param body height and build
 * @param browColor RGB of the eyebrows, or {@link #MATCH_HAIR}. Forms that colour the hair colour them as well
 * @param outfit one of {@link CharacterParts#outfits()}
 */
public record Look(int skin, String eyes, int eyeColor, String mouth, String outfit, int mainColor,
                   int trimColor, int browColor, Body body) {
    public static final int MATCH_HAIR = -1;
    public static final List<String> EYES = List.of("hero", "fierce", "calm", "bright", "graceful", "cold");
    public static final List<String> MOUTHS = List.of("neutral", "smile", "grin", "smirk", "stern", "soft");

    public static final Look NEW_CHARACTER =
            new Look(0xF0B88C, "hero", 0x2A2A32, "neutral", "gi", 0xEE7322, 0x2B4A9E);

    /** With eyebrows in the colour of the hair. */
    public Look(int skin, String eyes, int eyeColor, String mouth, String outfit, int mainColor, int trimColor) {
        this(skin, eyes, eyeColor, mouth, outfit, mainColor, trimColor, MATCH_HAIR, Body.AVERAGE);
    }

    public static final Codec<Look> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("skin").forGetter(Look::skin),
            Codec.STRING.fieldOf("eyes").forGetter(Look::eyes),
            Codec.INT.fieldOf("eye_color").forGetter(Look::eyeColor),
            Codec.STRING.fieldOf("mouth").forGetter(Look::mouth),
            Codec.STRING.fieldOf("outfit").forGetter(Look::outfit),
            Codec.INT.fieldOf("main_color").forGetter(Look::mainColor),
            Codec.INT.fieldOf("trim_color").forGetter(Look::trimColor),
            Codec.INT.optionalFieldOf("brow_color", MATCH_HAIR).forGetter(Look::browColor),
            Body.CODEC.optionalFieldOf("body", Body.AVERAGE).forGetter(Look::body)
    ).apply(instance, Look::new));

    public static final StreamCodec<ByteBuf, Look> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, Look::skin,
            ByteBufCodecs.stringUtf8(32), Look::eyes,
            ByteBufCodecs.INT, Look::eyeColor,
            ByteBufCodecs.stringUtf8(32), Look::mouth,
            ByteBufCodecs.stringUtf8(CharacterParts.MAX_NAME), Look::outfit,
            ByteBufCodecs.INT, Look::mainColor,
            ByteBufCodecs.INT, Look::trimColor,
            ByteBufCodecs.INT, Look::browColor,
            Body.STREAM_CODEC, Look::body,
            Look::new);

    boolean isValid() {
        return body.isValid() && EYES.contains(eyes) && MOUTHS.contains(mouth) && CharacterParts.isOutfit(outfit)
                && CharacterAppearance.isColor(skin) && CharacterAppearance.isColor(eyeColor)
                && CharacterAppearance.isColor(mainColor) && CharacterAppearance.isColor(trimColor)
                && (browColor == MATCH_HAIR || CharacterAppearance.isColor(browColor));
    }

    public Look withBrowColor(int value) {
        return new Look(skin, eyes, eyeColor, mouth, outfit, mainColor, trimColor, value, body);
    }

    public Look withSkin(int value) {
        return new Look(value, eyes, eyeColor, mouth, outfit, mainColor, trimColor, browColor, body);
    }

    public Look withEyes(String value) {
        return new Look(skin, value, eyeColor, mouth, outfit, mainColor, trimColor, browColor, body);
    }

    public Look withEyeColor(int value) {
        return new Look(skin, eyes, value, mouth, outfit, mainColor, trimColor, browColor, body);
    }

    public Look withMouth(String value) {
        return new Look(skin, eyes, eyeColor, value, outfit, mainColor, trimColor, browColor, body);
    }

    public Look withOutfit(String value) {
        return new Look(skin, eyes, eyeColor, mouth, value, mainColor, trimColor, browColor, body);
    }

    public Look withOutfitColors(int main, int trim) {
        return new Look(skin, eyes, eyeColor, mouth, outfit, main, trim, browColor, body);
    }

    public Look withBody(Body value) {
        return new Look(skin, eyes, eyeColor, mouth, outfit, mainColor, trimColor, browColor, value);
    }
}
