package com.alex2k.dragonblocksuper.player.form;

import java.util.Objects;
import java.util.function.Predicate;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** Shared settings for a transformation. Use a namespaced ID owned by your mod. */
public record PlayerForm(Identifier id, String translationKey, int initialChargeTicks, int masterySeconds,
                         float activationKiFraction, float initialDrainFraction, float masteredDrainFraction,
                         float damageMultiplier, int auraColor, Identifier hairMesh, int hairColor,
                         Predicate<ServerPlayer> canUse) {
    public PlayerForm {
        Objects.requireNonNull(id);
        Objects.requireNonNull(translationKey);
        Objects.requireNonNull(canUse);
        if (initialChargeTicks < 0 || masterySeconds < 1 || !fraction(activationKiFraction)
                || !fraction(initialDrainFraction) || !fraction(masteredDrainFraction)
                || masteredDrainFraction > initialDrainFraction
                || !Float.isFinite(damageMultiplier) || damageMultiplier <= 0) {
            throw new IllegalArgumentException("Invalid transformation settings: " + id);
        }
    }

    private static boolean fraction(float value) {
        return Float.isFinite(value) && value >= 0 && value <= 1;
    }
}
