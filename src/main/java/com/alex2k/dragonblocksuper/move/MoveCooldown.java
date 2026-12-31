package com.alex2k.dragonblocksuper.move;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** @param readyAt game time when the move can be used again */
public record MoveCooldown(long readyAt, int length) {
    public static final StreamCodec<ByteBuf, MoveCooldown> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, MoveCooldown::readyAt,
            ByteBufCodecs.VAR_INT, MoveCooldown::length,
            MoveCooldown::new);
}
