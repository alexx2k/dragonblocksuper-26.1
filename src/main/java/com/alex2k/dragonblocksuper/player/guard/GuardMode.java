package com.alex2k.dragonblocksuper.player.guard;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Whether a player is blocking. Decided by the server and synced to everyone who can see them. */
public enum GuardMode {
    DOWN, UP, BROKEN;

    public static final StreamCodec<ByteBuf, GuardMode> STREAM_CODEC =
            ByteBufCodecs.idMapper(id -> values()[Math.floorMod(id, values().length)], GuardMode::ordinal);
}
