package com.alex2k.dragonblocksuper.move;

/** What a move does when it is let go. Use one from {@link MoveShapes}, or write your own for something new. */
public interface MoveShape {
    MoveStyle style();

    /**
     * Runs on the server thread after the Ki has been paid. Nothing more is needed for costs, cooldowns or the pose.
     * {@link KiAttacks} has the mod's own attacks to build on.
     */
    void release(MoveRelease release);

    /**
     * Runs every tick while the pose of a style that {@link MoveStyle#keepsGoing} is held, for attacks that last.
     *
     * @param since ticks since the release, from 1
     */
    default void tick(MoveRelease release, int since) {
    }
}
