package com.alex2k.dragonblocksuper.player.ability;

import java.util.Objects;
import net.minecraft.resources.Identifier;

/**
 * A move or skill. A player must be taught it before the profile mentions it, then learns it with Training
 * Points.
 *
 * @param cost        Training Points to learn it
 * @param unlockLevel the level from which seeing someone do it is enough to be taught, or 0 if only
 *                    {@link Abilities#teach} does
 */
public record Ability(Identifier id, Kind kind, int cost, int unlockLevel) {
    /** Which profile page lists it. Attacks are moves, everything else is a skill. */
    public enum Kind { MOVE, SKILL }

    public Ability {
        Objects.requireNonNull(id);
        Objects.requireNonNull(kind);
        if (cost < 0 || unlockLevel < 0) {
            throw new IllegalArgumentException("Invalid ability settings: " + id);
        }
    }

    public String translationKey() {
        return "ability." + id.getNamespace() + "." + id.getPath();
    }

    /** The line under its name in the profile. */
    public String descriptionKey() {
        return translationKey() + ".description";
    }
}
