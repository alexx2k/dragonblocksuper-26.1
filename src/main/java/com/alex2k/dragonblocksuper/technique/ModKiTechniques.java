package com.alex2k.dragonblocksuper.technique;

import com.alex2k.dragonblocksuper.technique.projectile.KiProjectileTechnique;
import com.alex2k.dragonblocksuper.technique.projectile.impact.KiImpactType;

public class ModKiTechniques {

    public static final KiProjectileTechnique BASIC_KI_BLAST =
            new KiProjectileTechnique(
                    8,                      // Ki cost
                    12,                     // Cooldown ticks
                    4.0F,                   // Damage
                    1.5,                    // Speed
                    60,                     // Lifetime
                    0x4DA6FF,               // Blue RGB colour
                    0.35F,                  // Knockback
                    KiImpactType.DISSIPATE  // Impact behaviour
            );

    private ModKiTechniques() {
    }
}