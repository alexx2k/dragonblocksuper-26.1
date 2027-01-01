package com.alex2k.dragonblocksuper.player.form;

import java.util.List;
import java.util.Objects;

/**
 * The short film for the first time in a form. {@link #DEFAULT} suits any form, as it takes its name, colours, hair and
 * eyes from it, and is what a form gets without asking. Use {@link PlayerForm#withScene} for another.
 *
 * @param pulses  ticks at which the new form shows through for a moment
 * @param burst   the tick it breaks out for good
 * @param end     the tick the player has control again
 * @param hair    how the hair changes
 * @param thunder for the few forms that should shake the world more than others
 * @param lineKey translation key of the line under the form's name
 */
public record FormScene(List<Integer> pulses, int burst, int end, Hair hair, boolean thunder, String lineKey) {
    private static final String LINE = "screen.dragonblocksuper.awakening.";
    private static final int FIRST_PULSE = 16;
    /** Any closer and the flashing could hurt people who are sensitive to it. */
    private static final int PULSE_GAP = 10;
    private static final int LONGEST = 600;
    /** Room for the name after the burst. */
    private static final int AFTER = 50;

    public static final FormScene DEFAULT = new FormScene(List.of(22, 38, 52), 74, 136, Hair.RISE, false, LINE + "new_form");
    /** The very first transformation there is gets the most time. */
    static final FormScene SUPER_SAIYAN = new FormScene(List.of(38, 56, 72, 86, 99, 111), 134, 212, Hair.RISE, true,
            LINE + "legend");
    static final FormScene SUPER_SAIYAN_3 = new FormScene(List.of(30, 48, 65), 128, 206, Hair.GROW, true, LINE + "mane");

    static final FormScene MAX_POWER = new FormScene(List.of(24, 40, 54, 66), 92, 160, Hair.RISE, false, LINE + "limit");

    public enum Hair {
        /** Lifts a little more with every push, then breaks out after a held breath. */
        RISE(14, 6),
        /** For long hair. It shoots down the back in one go, with the camera behind it, before the burst. */
        GROW(36, 16);

        private final int lead;
        /** Ticks between the last pulse and that. */
        private final int calm;

        Hair(int lead, int calm) {
            this.lead = lead;
            this.calm = calm;
        }
    }

    public FormScene {
        pulses = List.copyOf(pulses);
        Objects.requireNonNull(hair);
        Objects.requireNonNull(lineKey);
        boolean apart = pulses.size() >= 2 && pulses.getFirst() >= FIRST_PULSE;
        for (int i = 1; apart && i < pulses.size(); i++) {
            apart = pulses.get(i) - pulses.get(i - 1) >= PULSE_GAP;
        }
        if (!apart || burst - hair.lead < pulses.getLast() + hair.calm || end < burst + AFTER || end > LONGEST) {
            throw new IllegalArgumentException("Scene needs two or more pulses from tick " + FIRST_PULSE + ", "
                    + PULSE_GAP + " apart, then " + (hair.lead + hair.calm) + " ticks to the burst and " + AFTER
                    + " to the end, " + LONGEST + " at most");
        }
    }

    public FormScene withLine(String key) {
        return new FormScene(pulses, burst, end, hair, thunder, key);
    }

    public FormScene withThunder() {
        return new FormScene(pulses, burst, end, hair, true, lineKey);
    }

    /** When the pushing is over: the held breath, or the hair shooting down. */
    public int turn() {
        return burst - hair.lead;
    }

    public boolean grows() {
        return hair == Hair.GROW;
    }

    /** When the fighter cries out with arms flung wide. */
    public int cry() {
        return grows() ? turn() : burst;
    }
}
