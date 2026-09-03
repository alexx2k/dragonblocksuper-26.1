package com.alex2k.dragonblocksuper.technique.projectile;

import com.alex2k.dragonblocksuper.technique.KiTechnique;
import com.alex2k.dragonblocksuper.technique.projectile.impact.KiImpactType;

public record KiProjectileTechnique(
        int kiCost,
        int cooldownTicks,
        float damage,
        double speed,
        int lifetime,
        int colour,
        float knockback,
        KiImpactType impactType
) implements KiTechnique {

    public KiProjectileTechnique {
        if (kiCost < 0) {
            throw new IllegalArgumentException(
                    "Ki cost cannot be negative"
            );
        }

        if (cooldownTicks < 0) {
            throw new IllegalArgumentException(
                    "Cooldown cannot be negative"
            );
        }

        if (damage < 0) {
            throw new IllegalArgumentException(
                    "Damage cannot be negative"
            );
        }

        if (speed <= 0) {
            throw new IllegalArgumentException(
                    "Speed must be positive"
            );
        }

        if (lifetime <= 0) {
            throw new IllegalArgumentException(
                    "Lifetime must be positive"
            );
        }

        if (knockback < 0) {
            throw new IllegalArgumentException(
                    "Knockback cannot be negative"
            );
        }

        if (impactType == null) {
            throw new IllegalArgumentException(
                    "Impact type cannot be null"
            );
        }
    }
}