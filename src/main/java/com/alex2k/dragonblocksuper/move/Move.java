package com.alex2k.dragonblocksuper.move;

import java.util.Objects;
import net.minecraft.resources.Identifier;

/**
 * A kind of attack players can learn, then make their own versions of. Use a namespaced ID owned by your mod.
 *
 * @param kiCost        Ki for a new fighter at normal power release. It grows with how hard the move hits
 * @param damage        base damage. A Basic Ki Blast is 4
 * @param cooldownTicks before this kind of move can be used again
 * @param chargeTicks   how long the key is held for full power. 0 fires at once
 * @param size          radius of the energy in blocks
 * @param reach         how far it goes in blocks
 * @param learnCost     Training Points to learn it
 * @param unlockLevel   the level from which seeing it is enough to be taught, or 0 if only {@code Abilities.teach} does
 */
public record Move(Identifier id, MoveShape shape, int kiCost, float damage, int cooldownTicks, int chargeTicks,
                   float size, float reach, int learnCost, int unlockLevel) {
    public Move {
        Objects.requireNonNull(id);
        Objects.requireNonNull(shape);
        Objects.requireNonNull(shape.style());
        if (kiCost < 0 || cooldownTicks < 0 || chargeTicks < 0 || learnCost < 0 || unlockLevel < 0
                || !positive(damage + 1) || damage < 0 || !positive(size) || !positive(reach)) {
            throw new IllegalArgumentException("Invalid move settings: " + id);
        }
    }

    private static boolean positive(float value) {
        return Float.isFinite(value) && value > 0;
    }

    // For Moves.edit. Each gives a copy with one thing changed.

    public Move withShape(MoveShape shape) {
        return new Move(id, shape, kiCost, damage, cooldownTicks, chargeTicks, size, reach, learnCost, unlockLevel);
    }

    public Move withKiCost(int kiCost) {
        return new Move(id, shape, kiCost, damage, cooldownTicks, chargeTicks, size, reach, learnCost, unlockLevel);
    }

    public Move withDamage(float damage) {
        return new Move(id, shape, kiCost, damage, cooldownTicks, chargeTicks, size, reach, learnCost, unlockLevel);
    }

    public Move withTiming(int cooldownTicks, int chargeTicks) {
        return new Move(id, shape, kiCost, damage, cooldownTicks, chargeTicks, size, reach, learnCost, unlockLevel);
    }

    public Move withRange(float size, float reach) {
        return new Move(id, shape, kiCost, damage, cooldownTicks, chargeTicks, size, reach, learnCost, unlockLevel);
    }

    public Move withLearning(int learnCost, int unlockLevel) {
        return new Move(id, shape, kiCost, damage, cooldownTicks, chargeTicks, size, reach, learnCost, unlockLevel);
    }

    public MoveStyle style() {
        return shape.style();
    }

    /** {@code ability.<namespace>.<path>}. Add {@code .description} for the line shown under it. */
    public String translationKey() {
        return "ability." + id.getNamespace() + "." + id.getPath();
    }
}
