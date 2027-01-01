package com.alex2k.dragonblocksuper;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class TrainingConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue TP_PER_TEN_HEALTH;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("training");
        // A new key: the older ones paid for each hit, so their numbers mean something else.
        TP_PER_TEN_HEALTH = builder
                .comment("Training Points for every 10 health (5 hearts) taken from hostile mobs, before the Control bonus. Set to 0 to disable.")
                .defineInRange("trainingPointsPerTenHealth", 12, 0, 10_000);
        builder.pop();
        SPEC = builder.build();
    }

    private TrainingConfig() {
    }
}
