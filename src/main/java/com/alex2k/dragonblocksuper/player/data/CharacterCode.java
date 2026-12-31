package com.alex2k.dragonblocksuper.player.data;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * A character from the creator as one line of text, to keep or share:
 * <pre>DBS1:saiyan:spiky:282B35:3F9DFF:F0B88C:hero:2A2A32:neutral:gi:EE7322:2B4A9E</pre>
 * Race, hair and its colour, Ki colour, skin colour, eyes and their colour, mouth, clothes and
 * their two colours. Hair and clothes from an addon are written {@code myaddon/afro}. Players keep these, so a new part needs a new number at the front and old codes must still work.
 */
public record CharacterCode(Race race, CharacterAppearance appearance) {
    private static final String START = "DBS1";
    private static final Pattern PATTERN = Pattern.compile("\\b" + START + "((?::[\\w./-]{1,64}){10}:[0-9A-Fa-f]{6})(?![\\w:])");

    public String write() {
        var look = appearance.look();
        return String.join(":", START, race.name().toLowerCase(Locale.ROOT),
                part(appearance.hairStyle()), hex(appearance.hairColor()), hex(appearance.auraColor()),
                hex(look.skin()), look.eyes(), hex(look.eyeColor()), look.mouth(),
                part(look.outfit()), hex(look.mainColor()), hex(look.trimColor()));
    }

    /** Finds a code anywhere in the text, as people paste a whole message. Empty if there is none or a part is unknown. */
    public static Optional<CharacterCode> read(String text) {
        var match = PATTERN.matcher(text);
        if (!match.find()) {
            return Optional.empty();
        }
        String[] parts = match.group(1).substring(1).split(":");
        try {
            var look = new Look(color(parts[4]), parts[5], color(parts[6]), parts[7], name(parts[8]),
                    color(parts[9]), color(parts[10]));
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
