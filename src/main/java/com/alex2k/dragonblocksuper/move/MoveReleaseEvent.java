package com.alex2k.dragonblocksuper.move;

import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

/** Posted on the NeoForge event bus, on the server, just before a move goes off. Cancel it and nothing is spent. */
public final class MoveReleaseEvent extends Event implements ICancellableEvent {
    private final MoveRelease release;

    public MoveReleaseEvent(MoveRelease release) {
        this.release = release;
    }

    public MoveRelease release() {
        return release;
    }
}
