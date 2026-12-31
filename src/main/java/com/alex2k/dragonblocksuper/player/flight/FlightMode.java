package com.alex2k.dragonblocksuper.player.flight;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;

/** How a player is flying. Decided by the server and synced to everyone who can see them. */
public enum FlightMode {
    NONE, HOVER, SPRINT;

    public static final StreamCodec<ByteBuf, FlightMode> STREAM_CODEC =
            ByteBufCodecs.idMapper(id -> values()[Math.floorMod(id, values().length)], FlightMode::ordinal);

    /** Read from the player's own flags. Only right on the server, or for the local player. */
    public static FlightMode of(Player player) {
        if (!player.isAlive() || player.isSpectator() || !player.getAbilities().flying) {
            return NONE;
        }
        return player.isSprinting() ? SPRINT : HOVER;
    }
}
