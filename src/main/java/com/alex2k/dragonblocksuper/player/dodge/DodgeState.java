package com.alex2k.dragonblocksuper.player.dodge;

/** One player's live dodge timing, in game ticks. Never saved. */
public final class DodgeState {
    private long readyTick;
    private long burstEndTick;
    private long safeUntilTick;
    private boolean evadeShown;

    boolean isReady(long tick) {
        return tick >= readyTick;
    }

    void start(long tick) {
        readyTick = tick + Dodge.COOLDOWN.ticks();
        burstEndTick = tick + Dodge.BURST_TICKS;
        safeUntilTick = tick + Dodge.SAFE.ticks();
        evadeShown = false;
    }

    boolean isBursting(long tick) {
        return tick < burstEndTick;
    }

    boolean isSafe(long tick) {
        return tick < safeUntilTick;
    }

    public void endSafety() {
        safeUntilTick = 0;
    }

    /** True the first time an attack misses during a dodge, so several misses give one cue. */
    boolean claimEvadeCue() {
        boolean first = !evadeShown;
        evadeShown = true;
        return first;
    }
}
