package com.alex2k.dragonblocksuper;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** One player's own display choices. The Settings button of the profile changes them. */
public final class ClientConfig {
    public enum Side { LEFT, RIGHT }

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue SHOW_STORY_TRACKER;
    public static final ModConfigSpec.EnumValue<Side> TRACKER_SIDE;
    public static final ModConfigSpec.IntValue TRACKER_SIZE;
    public static final ModConfigSpec.EnumValue<Side> KI_SIDE;
    public static final ModConfigSpec.IntValue SCREEN_SHAKE;
    public static final ModConfigSpec.IntValue FLASH_STRENGTH;
    public static final ModConfigSpec.BooleanValue SHOW_HINTS;
    public static final ModConfigSpec.BooleanValue FACE_SPEAKER;
    public static final ModConfigSpec.BooleanValue SKIP_SEEN;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> SEEN_SCENES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> SEEN_HINTS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        SHOW_STORY_TRACKER = builder
                .comment("Show the current quest on screen. The Quests page of the profile has a button for this.")
                .define("showStoryTracker", true);
        TRACKER_SIDE = builder.comment("Which top corner the quest tracker is in.")
                .defineEnum("trackerSide", Side.LEFT);
        TRACKER_SIZE = builder.comment("Size of the quest tracker in percent.")
                .defineInRange("trackerSize", 100, 50, 150);
        KI_SIDE = builder.comment("Which bottom corner the Ki readout is in. Narrow windows keep it above the hotbar.")
                .defineEnum("kiSide", Side.LEFT);
        SCREEN_SHAKE = builder.comment("How much explosions shake the view, in percent. 0 turns it off.")
                .defineInRange("screenShake", 60, 0, 100);
        FLASH_STRENGTH = builder.comment("How bright flashes on the screen are, in percent. 0 turns them off.")
                .defineInRange("flashStrength", 60, 0, 100);
        SHOW_HINTS = builder.comment("Explain controls the first time they are useful.")
                .define("showHints", true);
        SEEN_HINTS = builder.comment("Hints that have been shown already. Empty the list to see them again.")
                .defineListAllowEmpty("seenHints", List.of(), () -> "", value -> value instanceof String);
        FACE_SPEAKER = builder.comment("Turn the view to whoever is speaking in a conversation.")
                .define("faceSpeaker", true);
        SKIP_SEEN = builder.comment("Pass over scenes and conversations this player has already seen, in any world.")
                .define("skipSeenScenes", false);
        SEEN_SCENES = builder.comment("Scenes and lines that have been seen already.")
                .defineListAllowEmpty("seenScenes", List.of(), () -> "", value -> value instanceof String);
        SPEC = builder.build();
    }

    private ClientConfig() {
    }
}
