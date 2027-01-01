package com.alex2k.dragonblocksuper.move;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a player is doing with a move right now, synced to everyone who can see them. Never saved.
 *
 * @param serial goes up with every use, so two quick blasts are told apart
 * @param charge ticks to full power
 * @param size   radius of the energy being gathered
 */
public record MoveCast(Phase phase, int serial, MoveStyle style, int charge, float size, int color, int core,
                       MoveTrim trim) {
    public enum Phase {
        /** {@code STRUGGLING} is a wave that pushes against another. */
        NONE, CHARGING, RELEASED, STRUGGLING;

        static final StreamCodec<ByteBuf, Phase> STREAM_CODEC =
                ByteBufCodecs.idMapper(index -> values()[Math.clamp(index, 0, 3)], Phase::ordinal);
    }

    public static final MoveCast NONE = new MoveCast(Phase.NONE, 0, MoveStyle.BLAST, 0, 0, 0, 0,
            MoveTrim.CLASSIC);

    public static final StreamCodec<ByteBuf, MoveCast> STREAM_CODEC = StreamCodec.composite(
            Phase.STREAM_CODEC, MoveCast::phase,
            ByteBufCodecs.VAR_INT, MoveCast::serial,
            MoveStyle.STREAM_CODEC, MoveCast::style,
            ByteBufCodecs.VAR_INT, MoveCast::charge,
            ByteBufCodecs.FLOAT, MoveCast::size,
            ByteBufCodecs.INT, MoveCast::color,
            ByteBufCodecs.INT, MoveCast::core,
            MoveTrim.STREAM_CODEC, MoveCast::trim,
            MoveCast::new);

    MoveCast in(Phase next) {
        return new MoveCast(next, serial, style, charge, size, color, core, trim);
    }
}
