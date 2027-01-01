package com.alex2k.dragonblocksuper.move;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** How a player's move looks and sounds beyond its colours. None of it changes what the move does. */
public record MoveTrim(Form form, Trail trail, Voice voice) {
    /** The shape of the energy. */
    public enum Form {
        ROUND, LANCE, STAR, RING;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** What it leaves behind, or what runs along a beam. */
    public enum Trail {
        FLAMES, SPARKS, RIBBON, SPIRAL;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Voice {
        CLASSIC(1), DEEP(0.72F), SHARP(1.32F), ELECTRIC(1.08F);

        private final float pitch;

        Voice(float pitch) {
            this.pitch = pitch;
        }

        public float pitch() {
            return pitch;
        }

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final MoveTrim CLASSIC = new MoveTrim(Form.ROUND, Trail.FLAMES, Voice.CLASSIC);
    public static final Codec<MoveTrim> CODEC = Codec.INT.xmap(MoveTrim::unpack, MoveTrim::packed);
    public static final StreamCodec<ByteBuf, MoveTrim> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(MoveTrim::unpack, MoveTrim::packed);

    /** In one number, for saves and entities. New choices must go at the end of their list. */
    public int packed() {
        return form.ordinal() | trail.ordinal() << 4 | voice.ordinal() << 8;
    }

    /** Anything unknown becomes the plain one. */
    public static MoveTrim unpack(int packed) {
        return new MoveTrim(pick(Form.values(), packed), pick(Trail.values(), packed >> 4),
                pick(Voice.values(), packed >> 8));
    }

    private static <T> T pick(T[] values, int index) {
        int at = index & 15;
        return values[at < values.length ? at : 0];
    }

    public MoveTrim with(Form form) {
        return new MoveTrim(form, trail, voice);
    }

    public MoveTrim with(Trail trail) {
        return new MoveTrim(form, trail, voice);
    }

    public MoveTrim with(Voice voice) {
        return new MoveTrim(form, trail, voice);
    }
}
