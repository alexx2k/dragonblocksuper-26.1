package com.alex2k.dragonblocksuper.move;

import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/**
 * Posted on the NeoForge event bus, on the server, just before a move goes off. Cancel it and nothing is spent.
 * Change what it does with {@link #setRelease}, for example {@code event.release().withDamage(5)}.
 */
public final class MoveReleaseEvent extends Event implements ICancellableEvent {
    private MoveRelease release;

    public MoveReleaseEvent(MoveRelease release) {
        this.release = release;
    }

    public MoveRelease release() {
        return release;
    }

    /** The player and the move stay the same. */
    public void setRelease(MoveRelease changed) {
        if (changed.player() != release.player() || changed.move() != release.move()) {
            throw new IllegalArgumentException("Only the numbers and colours of a release can change");
        }
        release = changed;
    }
}
