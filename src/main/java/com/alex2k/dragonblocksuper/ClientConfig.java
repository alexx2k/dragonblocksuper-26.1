package com.alex2k.dragonblocksuper;

import net.neoforged.neoforge.common.ModConfigSpec;

/** One player's own display choices. */
public final class ClientConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue SHOW_STORY_TRACKER;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        SHOW_STORY_TRACKER = builder
                .comment("Show the current quest on screen. The Quests page of the profile has a button for this.")
                .define("showStoryTracker", true);
        SPEC = builder.build();
    }

    private ClientConfig() {
    }
}
