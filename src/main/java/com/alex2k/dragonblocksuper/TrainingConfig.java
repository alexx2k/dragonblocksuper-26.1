package com.alex2k.dragonblocksuper;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class TrainingConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue TP_PER_BASIC_KI_BLAST_HIT;
    public static final ModConfigSpec.IntValue TP_PER_MELEE_HIT;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("training");
        TP_PER_BASIC_KI_BLAST_HIT = builder
                .comment("Base TP for damaging a hostile mob with a Basic Ki Blast, before the Control bonus. Stronger moves pay more in proportion. Set to 0 to disable.")
                // Keep the saved key so worlds retain their configured reward.
                .defineInRange("controlXpPerBasicKiBlastHit", 8, 0, 10_000);
        TP_PER_MELEE_HIT = builder
                .comment("Base TP for a successful melee hit against a hostile mob. Set to 0 to disable.")
                .defineInRange("tpPerMeleeHit", 14, 0, 10_000);
        builder.pop();
        SPEC = builder.build();
    }

    private TrainingConfig() {
    }
}
