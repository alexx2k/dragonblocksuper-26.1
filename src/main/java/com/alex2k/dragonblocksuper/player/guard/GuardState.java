package com.alex2k.dragonblocksuper.player.guard;

/** One player's live blocking state, in game ticks. Never saved. */
public final class GuardState {
    private boolean held;
    private long perfectUntilTick;
    private long loweredTick;
    private long brokenUntilTick;
    private long blockedTick = -1;
    private long perfectTick = -1;
    /** Damage caught that has not recovered yet. */
    private float worn;
    private long restUntilTick;
    private long recoveredTick;

    /** Wears the guard down by what it caught. Returns true once it cannot take any more. */
    boolean wear(long tick, float damage, float capacity) {
        worn += damage;
        restUntilTick = tick + Guard.RECOVERY_DELAY_TICKS;
        return worn >= capacity;
    }

    /** Recovers a little each game tick once hits stop landing: slowly behind a raised guard, faster when it is down. */
    void recover(long tick, float capacity, boolean up) {
        // More than one call in a tick, from pressing the key, must not recover more.
        if (tick == recoveredTick) {
            return;
        }
        recoveredTick = tick;
        if (worn > 0 && tick >= restUntilTick) {
            worn = Math.max(0, worn - capacity / (up ? Guard.RECOVERY_TICKS_UP : Guard.RECOVERY_TICKS_DOWN));
        }
    }

    int strengthPercent(float capacity) {
        return Math.clamp(Math.round(100 * (1 - worn / capacity)), 0, 100);
    }

    boolean isHeld() {
        return held;
    }

    void setHeld(boolean held) {
        this.held = held;
    }

    void raise(long tick) {
        // Tapping the key over and over must not make every hit a perfect block.
        perfectUntilTick = tick - loweredTick >= Guard.PERFECT_REST_TICKS ? tick + Guard.PERFECT.ticks() : 0;
        blockedTick = -1;
        perfectTick = -1;
    }

    void lower(long tick) {
        loweredTick = tick;
    }

    /** A broken guard starts again from empty, so it is still weak when the cooldown ends. */
    void shatter(long tick, float capacity) {
        held = false;
        worn = capacity;
        restUntilTick = tick + Guard.RECOVERY_DELAY_TICKS;
        brokenUntilTick = tick + Guard.BROKEN.ticks();
    }

    boolean isBroken(long tick) {
        return tick < brokenUntilTick;
    }

    boolean isPerfect(long tick) {
        return tick < perfectUntilTick;
    }

    void markBlocked(long tick) {
        blockedTick = tick;
    }

    void markPerfect(long tick) {
        perfectTick = tick;
    }

    boolean blockedAt(long tick) {
        return blockedTick == tick;
    }

    boolean perfectAt(long tick) {
        return perfectTick == tick;
    }
}
