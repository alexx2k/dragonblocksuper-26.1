package com.alex2k.dragonblocksuper.player.data;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * A character from the creator as one line of text, to keep or share:
 * <pre>DBS1:saiyan:spiky:282B35:3F9DFF:F0B88C:hero:2A2A32:neutral:gi:EE7322:2B4A9E</pre>
 * Race, hair and its colour, Ki colour, skin colour, eyes and their colour, mouth, clothes and
 * their two colours. {@code DBS2} adds the colour of the eyebrows at the end, and is only written when they do not match
 * the hair. Hair and clothes from an addon are written {@code myaddon/afro}. Players keep these, so a new part needs a new number at the front and old codes must still work.
 */
public record CharacterCode(Race race, CharacterAppearance appearance) {
    private static final String START = "DBS1";
    private static final String START_WITH_BROWS = "DBS2";
    private static final Pattern PATTERN = Pattern.compile("\\b(?:" + START + "|" + START_WITH_BROWS
            + ")((?::[\\w./-]{1,64}){10,11}:[0-9A-Fa-f]{6})(?![\\w:])");

    public String write() {
        var look = appearance.look();
        boolean brows = look.browColor() != Look.MATCH_HAIR;
        String code = String.join(":", brows ? START_WITH_BROWS : START, race.name().toLowerCase(Locale.ROOT),
                part(appearance.hairStyle()), hex(appearance.hairColor()), hex(appearance.auraColor()),
                hex(look.skin()), look.eyes(), hex(look.eyeColor()), look.mouth(),
                part(look.outfit()), hex(look.mainColor()), hex(look.trimColor()));
        return brows ? code + ":" + hex(look.browColor()) : code;
    }

    /** Finds a code anywhere in the text, as people paste a whole message. Empty if there is none or a part is unknown. */
    public static Optional<CharacterCode> read(String text) {
        var match = PATTERN.matcher(text);
        if (!match.find()) {
            return Optional.empty();
        }
        String[] parts = match.group(1).substring(1).split(":");
        boolean brows = match.group().startsWith(START_WITH_BROWS);
        if (parts.length != (brows ? 12 : 11)) {
            return Optional.empty();
        }
        try {
            var look = new Look(color(parts[4]), parts[5], color(parts[6]), parts[7], name(parts[8]),
                    color(parts[9]), color(parts[10]), brows ? color(parts[11]) : Look.MATCH_HAIR);
            var appearance = CharacterAppearance.DEFAULT.withHair(name(parts[1]), color(parts[2]))
                    .withAura(color(parts[3])).withLook(look);
            var race = Race.valueOf(parts[0].toUpperCase(Locale.ROOT));
            return appearance.isValid() ? Optional.of(new CharacterCode(race, appearance)) : Optional.empty();
        } catch (IllegalArgumentException unknown) {
            return Optional.empty();
        }
    }

    /** A colon already separates the parts, so an addon's name gets a slash in its place. */
    private static String part(String name) {
        return name.replaceFirst(":", "/");
    }

    private static String name(String part) {
        return part.replaceFirst("/", ":");
    }

    private static String hex(int rgb) {
        return String.format(Locale.ROOT, "%06X", rgb);
    }

    private static int color(String text) {
        if (text.length() != 6) {
            throw new IllegalArgumentException(text);
        }
        return Integer.parseInt(text, 16);
    }
}
