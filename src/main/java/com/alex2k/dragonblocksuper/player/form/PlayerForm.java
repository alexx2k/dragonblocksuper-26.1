package com.alex2k.dragonblocksuper.player.form;

import java.util.Objects;
import java.util.function.Predicate;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Shared settings for a transformation. Use a namespaced ID owned by your mod.
 *
 * @param hairMesh hair while transformed, or null for the player's own. A mesh at {@code <hairMesh>/<style>.mesh} (without
 *                 the first ".mesh") is used instead for players with that hair style
 * @param masterySeconds how much training it takes to its full power, in seconds of a fight. See {@link FormTraining}
 * @param controlSeconds how much training it takes until it costs no Ki at all, mastery included, or {@link #NO_CONTROL}
 * @param damageMultiplier the power of the form once mastered. It multiplies every blow and Ki attack. See {@link #power}
 * @param freshMultiplier its power the very first time. It grows from here with every second the form is held
 * @param hidesBrows whether the eyebrows disappear. Only seen on faces from the creator
 * @param bulk how much the muscles swell, on top of the player's own build. 100 is as much as the creator goes either way
 * @param eyeColor RGB of the eyes while transformed, or {@link #OWN_EYES}. Only seen on faces from the creator
 * @param scene the film for the first time. {@link FormScene#DEFAULT} unless it says otherwise, or null for none
 */
public record PlayerForm(Identifier id, String translationKey, int initialChargeTicks, int masterySeconds,
                         float activationKiFraction, float initialDrainFraction, float masteredDrainFraction,
                         int controlSeconds, float freshMultiplier, float damageMultiplier, int auraColor, Identifier hairMesh,
                         int hairColor, int eyeColor, boolean hidesBrows, int bulk, @Nullable FormScene scene, Predicate<ServerPlayer> canUse) {
    public static final int OWN_EYES = -1;
    /** The form always costs Ki, however long it is trained. */
    public static final int NO_CONTROL = 0;
    /** How much of its extra power a form gives the first time, unless it says otherwise. */
    private static final float UNMASTERED = 2 / 3.0F;

    public PlayerForm(Identifier id, String translationKey, int initialChargeTicks, int masterySeconds,
                      float activationKiFraction, float initialDrainFraction, float masteredDrainFraction,
                      float damageMultiplier, int auraColor, Identifier hairMesh, int hairColor,
                      Predicate<ServerPlayer> canUse) {
        this(id, translationKey, initialChargeTicks, masterySeconds, activationKiFraction, initialDrainFraction,
                masteredDrainFraction, damageMultiplier, auraColor, hairMesh, hairColor, OWN_EYES, canUse);
    }

    public PlayerForm(Identifier id, String translationKey, int initialChargeTicks, int masterySeconds,
                      float activationKiFraction, float initialDrainFraction, float masteredDrainFraction,
                      float damageMultiplier, int auraColor, Identifier hairMesh, int hairColor, int eyeColor,
                      Predicate<ServerPlayer> canUse) {
        this(id, translationKey, initialChargeTicks, masterySeconds, activationKiFraction, initialDrainFraction,
                masteredDrainFraction, NO_CONTROL, 1 + (damageMultiplier - 1) * UNMASTERED, damageMultiplier, auraColor, hairMesh,
                hairColor, eyeColor, false, 0, FormScene.DEFAULT, canUse);
    }

    /** The same form with another power for the first time. The further below the mastered one, the more there is to gain. */
    public PlayerForm withFreshMultiplier(float multiplier) {
        return new PlayerForm(id, translationKey, initialChargeTicks, masterySeconds, activationKiFraction,
                initialDrainFraction, masteredDrainFraction, controlSeconds, multiplier, damageMultiplier, auraColor, hairMesh, hairColor,
                eyeColor, hidesBrows, bulk, scene, canUse);
    }

    /**
     * The same form with a second stage after mastery. Its Ki cost keeps falling and is gone after this many seconds of
     * training, mastery included.
     */
    public PlayerForm withControl(int seconds) {
        return new PlayerForm(id, translationKey, initialChargeTicks, masterySeconds, activationKiFraction,
                initialDrainFraction, masteredDrainFraction, seconds, freshMultiplier, damageMultiplier, auraColor,
                hairMesh, hairColor, eyeColor, hidesBrows, bulk, scene, canUse);
    }

    /** The same form without eyebrows. */
    public PlayerForm withoutBrows() {
        return new PlayerForm(id, translationKey, initialChargeTicks, masterySeconds, activationKiFraction,
                initialDrainFraction, masteredDrainFraction, controlSeconds, freshMultiplier, damageMultiplier, auraColor, hairMesh,
                hairColor, eyeColor, true, bulk, scene, canUse);
    }

    /** The same form with muscles that swell. 100 takes a normal player to the strongest build of the creator. */
    public PlayerForm withBulk(int value) {
        return new PlayerForm(id, translationKey, initialChargeTicks, masterySeconds, activationKiFraction,
                initialDrainFraction, masteredDrainFraction, controlSeconds, freshMultiplier, damageMultiplier, auraColor, hairMesh,
                hairColor, eyeColor, hidesBrows, value, scene, canUse);
    }

    /** The same form with another scene for the first time, or null to change at once like every other time. */
    public PlayerForm withScene(@Nullable FormScene value) {
        return new PlayerForm(id, translationKey, initialChargeTicks, masterySeconds, activationKiFraction,
                initialDrainFraction, masteredDrainFraction, controlSeconds, freshMultiplier, damageMultiplier, auraColor, hairMesh,
                hairColor, eyeColor, hidesBrows, bulk, value, canUse);
    }

    public PlayerForm {
        Objects.requireNonNull(id);
        Objects.requireNonNull(translationKey);
        Objects.requireNonNull(canUse);
        if (bulk < 0 || bulk > 200 || initialChargeTicks < 0 || masterySeconds < 1 || !fraction(activationKiFraction)
                || !fraction(initialDrainFraction) || !fraction(masteredDrainFraction)
                || masteredDrainFraction > initialDrainFraction
                || controlSeconds != NO_CONTROL && controlSeconds < masterySeconds
                || !Float.isFinite(damageMultiplier) || damageMultiplier <= 0
                || !Float.isFinite(freshMultiplier) || freshMultiplier <= 0) {
            throw new IllegalArgumentException("Invalid transformation settings: " + id);
        }
    }

    /**
     * What the form does for someone who mastered it this far.
     *
     * @param mastery from 0 to 1
     */
    public Power power(float mastery) {
        return new Power(freshMultiplier + (damageMultiplier - freshMultiplier) * mastery);
    }

    /** Translation key of an optional short name, such as SSJ2, for where the full one does not fit. */
    public String shortKey() {
        return translationKey + ".short";
    }

    /** How long the form can be trained in all. */
    public int trainingSeconds() {
        return Math.max(masterySeconds, controlSeconds);
    }

    /** From 0 to 1, how far someone who trained it this long is on the way from mastery to using no Ki. */
    public float control(int seconds) {
        if (controlSeconds == NO_CONTROL || seconds < masterySeconds) {
            return 0;
        }
        return seconds >= controlSeconds ? 1 : (seconds - masterySeconds) / (float) (controlSeconds - masterySeconds);
    }

    /** Share of maximum Ki the form costs each second, for someone who trained it this long in all. */
    public float drain(int seconds) {
        float mastery = Math.min(1, seconds / (float) masterySeconds);
        return (initialDrainFraction + (masteredDrainFraction - initialDrainFraction) * mastery) * (1 - control(seconds));
    }

    /** Share of maximum Ki it costs to take on the form. */
    public float activation(int seconds) {
        return activationKiFraction * (1 - control(seconds));
    }

    /** @param damage what every blow and Ki attack is multiplied by. Everything else follows from it */
    public record Power(float damage) {
        public static final Power BASE = new Power(1);
        private static final float MOST_SPEED = 0.4F;

        /** The same with only part of what it adds, or more of it, as a world's owner decides. */
        public Power share(float part) {
            return part == 1 ? this : new Power(Math.max(0.1F, 1 + (damage - 1) * part));
        }

        /** What damage taken is divided by. Half of what is added to damage. */
        public float toughness() {
            return 1 + (damage - 1) * 0.5F;
        }

        /** Share of extra movement speed. Faster than this and nobody could steer. */
        public float speedBonus() {
            return Math.min(MOST_SPEED, (damage - 1) * 0.25F);
        }
    }

    private static boolean fraction(float value) {
        return Float.isFinite(value) && value >= 0 && value <= 1;
    }
}
