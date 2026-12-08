package com.alex2k.dragonblocksuper;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class TrainingConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue CONTROL_XP_PER_BASIC_KI_BLAST_HIT;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("training");
        CONTROL_XP_PER_BASIC_KI_BLAST_HIT = builder
                .comment("Control XP for damaging a hostile mob with a Basic Ki Blast. Set to 0 to disable.")
                .defineInRange("controlXpPerBasicKiBlastHit", 25, 0, 10_000);
        builder.pop();
        SPEC = builder.build();
    }

    private TrainingConfig() {
    }
}
