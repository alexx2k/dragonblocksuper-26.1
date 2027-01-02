package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * One fight or scene in progress. {@link Encounters} decides when it starts, resets and who gets credit. A subclass
 * only plays it out and calls {@link #succeed} at the end. Nothing here is saved: a restart begins the fight again.
 */
public abstract class Encounter {
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    protected final ServerLevel level;
    protected final Identifier site;
    protected final BlockPos middle;

    /** How much harder than usual it is. Only {@link ImageTraining} changes it. */
    protected float hardness = 1;
    boolean running;
    boolean succeeded;
    int count;
    int emptyTicks;
    int waitingTicks;
    /** How long it has been going on. */
    int runningTicks;
    /** Nobody is coming back to it, so it need not wait. */
    boolean over;

    protected Encounter(ServerLevel level, Identifier site, BlockPos middle) {
        this.level = level;
        this.site = site;
        this.middle = middle;
    }

    /** Every tick from the moment a player comes near until the fight starts. Puts the enemies in place. */
    protected void stage() {
    }

    /** The first participant is here and has finished listening. */
    protected void begin() {
    }

    /** Every tick of the fight. The list is never empty: with nobody inside, nothing moves on. */
    protected abstract void fight(List<ServerPlayer> participants);

    /** Nobody remains inside. Stop targeting players and hide any bar while the reset timer runs. */
    protected void pause() {
    }

    /** Clean up, whether won, reset or shut down. */
    protected void end(boolean won) {
    }

    /** A participant asked to skip it. Only scenes care. */
    void skip(ServerPlayer player) {
    }

    /** A participant hit a friendly character. Returns whether the hit landed. */
    protected boolean struck(StoryNpc npc, ServerPlayer player) {
        return false;
    }

    protected final void succeed() {
        succeeded = true;
    }

    /** Ends as soon as the last participant has left. */
    protected final void endWhenLeft() {
        over = true;
    }

    /** Shown in every participant's tracker, out of the type's goal. */
    protected final void setCount(int count) {
        this.count = count;
    }

    /** An arrow for the overlay that points from where a player looks to a place. */
    protected static String arrowTo(ServerPlayer player, Vec3 place) {
        Vec3 way = place.subtract(player.position());
        double turns = Math.atan2(-way.x, way.z) / (2 * Math.PI) - player.getYRot() / 360.0;
        return ARROWS[Math.floorMod(Math.round(turns * ARROWS.length), ARROWS.length)];
    }

    protected final int count() {
        return count;
    }

    /** Makes sure the ground is there to look at, as a player may have only just arrived. */
    final void loadAround(int blocks) {
        for (int x = middle.getX() - blocks >> 4; x <= middle.getX() + blocks >> 4; x++) {
            for (int z = middle.getZ() - blocks >> 4; z <= middle.getZ() + blocks >> 4; z++) {
                level.getChunk(x, z);
            }
        }
    }
}
