package com.alex2k.dragonblocksuper.player.form;

import java.util.Objects;
import java.util.function.Predicate;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * Shared settings for a transformation. Use a namespaced ID owned by your mod.
 *
 * @param hairMesh hair while transformed, or null for the player's own. A mesh at {@code <hairMesh>/<style>.mesh} (without
 *                 the first ".mesh") is used instead for players with that hair style
 * @param eyeColor RGB of the eyes while transformed, or {@link #OWN_EYES}. Only seen on faces from the creator
 */
public record PlayerForm(Identifier id, String translationKey, int initialChargeTicks, int masterySeconds,
                         float activationKiFraction, float initialDrainFraction, float masteredDrainFraction,
                         float damageMultiplier, int auraColor, Identifier hairMesh, int hairColor,
                         int eyeColor, Predicate<ServerPlayer> canUse) {
    public static final int OWN_EYES = -1;

    public PlayerForm(Identifier id, String translationKey, int initialChargeTicks, int masterySeconds,
                      float activationKiFraction, float initialDrainFraction, float masteredDrainFraction,
                      float damageMultiplier, int auraColor, Identifier hairMesh, int hairColor,
                      Predicate<ServerPlayer> canUse) {
        this(id, translationKey, initialChargeTicks, masterySeconds, activationKiFraction, initialDrainFraction,
                masteredDrainFraction, damageMultiplier, auraColor, hairMesh, hairColor, OWN_EYES, canUse);
    }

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
