package com.alex2k.dragonblocksuper.technique;

import com.alex2k.dragonblocksuper.technique.projectile.KiProjectileTechnique;

public class ModKiTechniques {

    public static final KiProjectileTechnique BASIC_KI_BLAST =
            new KiProjectileTechnique(
                    5,          // Ki cost
                    5,          // Cooldown ticks
                    4.0F,       // Damage
                    1.5,        // Speed
                    60,         // Lifetime
                    0x4DA6FF    // Blue RGB colour
            );

    private ModKiTechniques() {
    }
}