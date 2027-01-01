package com.alex2k.dragonblocksuper.client.screen;

import com.alex2k.dragonblocksuper.player.ability.Abilities;
import net.minecraft.client.Minecraft;
import com.alex2k.dragonblocksuper.client.data.ClientPlayerData;
import com.alex2k.dragonblocksuper.player.data.Attributes;
import com.alex2k.dragonblocksuper.player.progression.AttributeProgressionService;
import com.alex2k.dragonblocksuper.player.progression.AttributeType;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/**
 * Current and next-rank effects for the profile, calculated with the same formulas the server applies.
 * Display only. The server still decides every value.
 */
record StatReadout(Component effect, Component next, Component detail) {
    private static final String KEY = "screen.dragonblocksuper.profile.readout.";

    static StatReadout of(AttributeType attribute) {
        int rank = ClientPlayerData.getAttribute(attribute);
        boolean capped = rank >= AttributeProgressionService.MAX_TRAINING_RANK;
        int after = capped ? rank : rank + 1;
        float release = ClientPlayerData.getReleasePercent() / 100.0F;
        int spirit = ClientPlayerData.getSpirit();
        int control = ClientPlayerData.getControl();
        Component atRelease = line("at_release", ClientPlayerData.getReleasePercent());

        return switch (attribute) {
            case STRENGTH -> make("melee", capped,
                    "+" + decimal(PlayerStatCalculator.getMeleeDamageBonus(rank) * release),
                    "+" + decimal(PlayerStatCalculator.getMeleeDamageBonus(after) * release), atRelease);
            case VITALITY -> make("health", capped,
                    "+" + decimal(PlayerStatCalculator.getMaxHealthBonus(rank)),
                    "+" + decimal(PlayerStatCalculator.getMaxHealthBonus(after)), Component.empty());
            case SPIRIT -> make("ki", capped,
                    Integer.toString(PlayerStatCalculator.getMaxKi(rank, control)),
                    Integer.toString(PlayerStatCalculator.getMaxKi(after, control)),
                    recovery(regen(rank, control), regen(after, control)));
            case AGILITY -> make("speed", capped,
                    "+" + decimal(PlayerStatCalculator.getMovementSpeedBonus(rank) * 100) + "%",
                    "+" + decimal(PlayerStatCalculator.getMovementSpeedBonus(after) * 100) + "%",
                    knowsFlight()
                            ? line("armor_flight", decimal(PlayerStatCalculator.getArmorBonus(rank)),
                                    decimal(PlayerStatCalculator.getArmorBonus(after)), flight(rank), flight(after))
                            : line("armor", decimal(PlayerStatCalculator.getArmorBonus(rank)),
                                    decimal(PlayerStatCalculator.getArmorBonus(after))));
            case CONTROL -> make("ki", capped,
                    Integer.toString(PlayerStatCalculator.getMaxKi(spirit, rank)),
                    Integer.toString(PlayerStatCalculator.getMaxKi(spirit, after)),
                    line("control", bonus(rank), bonus(after), PlayerStatCalculator.getMaxReleasePercent(rank),
                            PlayerStatCalculator.getMaxReleasePercent(after)));
            case WILLPOWER -> make("blast", capped,
                    "+" + decimal(PlayerStatCalculator.getKiDamageBonus(rank) * release),
                    "+" + decimal(PlayerStatCalculator.getKiDamageBonus(after) * release), atRelease);
        };
    }

    private static StatReadout make(String name, boolean capped, String now, String next, Component detail) {
        return new StatReadout(line(name, now), capped ? Component.empty() : Component.literal(" → " + next), detail);
    }

    private static Component line(String name, Object... values) {
        return Component.translatable(KEY + name, values);
    }

    private static Component recovery(String now, String next) {
        return now.equals(next) ? line("recovery_same", now) : line("recovery", now, next);
    }

    private static String regen(int spirit, int control) {
        return decimal(PlayerStatCalculator.getKiRegen(new Attributes(1, 1, spirit, 1, control, 1)));
    }

    /** The reward bonus as a percentage, read from the shared formula with a base of 100. */
    private static int bonus(int control) {
        return PlayerStatCalculator.getTrainingReward(100, control) - 100;
    }

    /** Flight is not mentioned to anyone who has never been taught it. */
    static boolean knowsFlight() {
        var player = Minecraft.getInstance().player;
        return player != null && Abilities.find(Abilities.FLIGHT.id()).filter(Abilities.book(player)::knows).isPresent();
    }

    /** Flying speed as a percentage of Creative's. */
    private static int flight(int agility) {
        return Math.round(PlayerStatCalculator.getFlightSpeed(agility) / 0.05F * 100);
    }

    static String decimal(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
