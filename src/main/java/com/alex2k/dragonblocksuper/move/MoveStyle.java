package com.alex2k.dragonblocksuper.move;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** How a move looks: the fighter's pose, the energy in their hands while charging, and the menu preview. */
public enum MoveStyle {
    /** One hand thrust forward. */
    BLAST(7),
    /** Hands cupped at the hip, then both thrust forward for as long as the beam lasts. */
    WAVE(36),
    /** Both hands overhead, then thrown down. */
    BOMB(12),
    /** Arms crossed, then flung wide. */
    BURST(14),
    /** Both hands punching bolts forward in turn. */
    BARRAGE(34),
    /** Hands spread beside the eyes. */
    FLASH(16),
    /** One hand raised flat overhead, then swung forward. */
    DISC(12);

    public static final StreamCodec<ByteBuf, MoveStyle> STREAM_CODEC =
            ByteBufCodecs.idMapper(index -> values()[Math.clamp(index, 0, values().length - 1)], MoveStyle::ordinal);

    /** How long the pose is held after letting go. */
    private final int releaseTicks;

    MoveStyle(int releaseTicks) {
        this.releaseTicks = releaseTicks;
    }

    /** One hand only. The other keeps what it holds. */
    public boolean oneHanded() {
        return this == BLAST || this == DISC;
    }

    /** Whether the fighter is still busy after letting go, and slowed. */
    public boolean keepsGoing() {
        return this == WAVE || this == BARRAGE;
    }

    public int releaseTicks() {
        return releaseTicks;
    }
}
