package com.alex2k.dragonblocksuper.player.pole;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

/**
 * What a growing Power Pole is doing. Everyone near sees it, and it is never saved.
 *
 * @param serial a new number for every use
 * @param length how far it reaches from the hands, in blocks
 * @param ticks  how long it stays out before it shrinks again
 * @param base   the spot on the ground it stands on while it lifts someone
 */
public record PoleState(Use use, int serial, float length, int ticks, Vec3 base) {
    /** Order is part of the protocol. */
    public enum Use { NONE, THRUST, VAULT }

    public static final int GROW_TICKS = 4;
    public static final int SHRINK_TICKS = 5;
    public static final PoleState NONE = new PoleState(Use.NONE, 0, 0, 0, Vec3.ZERO);

    public static final StreamCodec<ByteBuf, PoleState> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(i -> Use.values()[Math.clamp(i, 0, Use.values().length - 1)], Use::ordinal), PoleState::use,
            ByteBufCodecs.VAR_INT, PoleState::serial,
            ByteBufCodecs.FLOAT, PoleState::length,
            ByteBufCodecs.VAR_INT, PoleState::ticks,
            Vec3.STREAM_CODEC, PoleState::base,
            PoleState::new);

    /** How much of its length is out after some ticks, from 0 to 1. It shoots out and slides back. */
    public float grown(float age) {
        float out = Math.clamp(age / GROW_TICKS, 0.0F, 1.0F);
        float back = Math.clamp((age - ticks) / SHRINK_TICKS, 0.0F, 1.0F);
        return (1 - (1 - out) * (1 - out)) * (1 - back * back * (3 - 2 * back));
    }

    public int duration() {
        return ticks + SHRINK_TICKS;
    }
}
