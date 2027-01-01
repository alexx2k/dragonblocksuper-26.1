package com.alex2k.dragonblocksuper;

import net.neoforged.neoforge.common.ModConfigSpec;

/** What a world's owner decides. Saved with the world, and known to everyone who joins it. */
public final class ServerConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue TP_PER_TEN_HEALTH;
    public static final ModConfigSpec.IntValue WEIGHT_TRAINING;
    public static final ModConfigSpec.IntValue FORM_POWER;
    public static final ModConfigSpec.BooleanValue BREAK_GROUND;
    public static final ModConfigSpec.IntValue REPAIR_SECONDS;
    public static final ModConfigSpec.BooleanValue BEAM_STRUGGLES;
    public static final ModConfigSpec.IntValue PARTY_SIZE;
    public static final ModConfigSpec.BooleanValue SHARE_DRAGON_BALLS;
    public static final ModConfigSpec.IntValue BALL_SLEEP_MINUTES;
    public static final ModConfigSpec.BooleanValue SHARE_QUESTS;
    public static final ModConfigSpec.BooleanValue DUELS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("training");
        // A new key: the older ones paid for each hit, so their numbers mean something else.
        TP_PER_TEN_HEALTH = builder
                .comment("Training Points for every 10 health (5 hearts) taken from hostile mobs, before the Control bonus. Set to 0 to disable.")
                .defineInRange("trainingPointsPerTenHealth", 12, 0, 10_000);
        WEIGHT_TRAINING = builder
                .comment("How much of their extra Training Points training weights give, in percent. 0 makes them only heavy.")
                .defineInRange("trainingWeights", 100, 0, 1000);
        builder.pop();
        builder.push("fights");
        FORM_POWER = builder
                .comment("How much of their extra power transformations give, in percent. 0 makes them looks only.")
                .defineInRange("transformationPower", 100, 0, 500);
        BREAK_GROUND = builder
                .comment("Hard impacts break natural ground, such as grass, stone and leaves. It repairs itself. Buildings are never harmed.")
                .define("breakGround", true);
        REPAIR_SECONDS = builder
                .comment("Seconds until broken ground repairs itself.")
                .defineInRange("repairSeconds", 20, 3, 600);
        BEAM_STRUGGLES = builder
                .comment("Two waves that meet push against each other. When off, they pass through.")
                .define("beamStruggles", true);
        builder.pop();
        builder.push("friends");
        PARTY_SIZE = builder
                .comment("The most players in one party. 1 turns parties off.")
                .defineInRange("partySize", 4, 1, 16);
        SHARE_DRAGON_BALLS = builder
                .comment("A Dragon Ball found by one member counts for the whole party.")
                .define("shareDragonBalls", true);
        BALL_SLEEP_MINUTES = builder
                .comment("Minutes until a player can find Dragon Balls or call Shenron again after he was called.")
                .defineInRange("dragonBallSleepMinutes", 10, 0, 1440);
        SHARE_QUESTS = builder
                .comment("Members who stand together and are on the same quest step finish it together.")
                .define("shareQuests", true);
        DUELS = builder
                .comment("Players can challenge each other to friendly duels. They also need the pvp game rule.")
                .define("duels", true);
        builder.pop();
        SPEC = builder.build();
    }

    private ServerConfig() {
    }
}
