package com.alex2k.dragonblocksuper.player.data;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * A character from the creator as one line of text, to keep or share:
 * <pre>DBS1:saiyan:spiky:282B35:3F9DFF:F0B88C:hero:2A2A32:neutral:gi:EE7322:2B4A9E</pre>
 * Race, hair and its colour, Ki colour, skin colour, eyes and their colour, mouth, clothes and
 * their two colours. {@code DBS2} adds the colour of the eyebrows at the end, and is only written when they do not match
 * the hair. {@code DBS3} has the eyebrows, or {@code hair}, and then height and build, and is only written for a body that
 * is not average. Hair and clothes from an addon are written {@code myaddon/afro}. Players keep these, so a new part needs a new number at the front and old codes must still work.
 */
public record CharacterCode(Race race, CharacterAppearance appearance) {
    private static final String START = "DBS1";
    private static final String START_WITH_BROWS = "DBS2";
    private static final String START_WITH_BODY = "DBS3";
    private static final String LIKE_HAIR = "hair";
    private static final String COLOR = ":[0-9A-Fa-f]{6}";
    private static final Pattern PATTERN = Pattern.compile("\\b(?:(?:" + START + "|" + START_WITH_BROWS
            + ")(?::[\\w./-]{1,64}){10,11}" + COLOR + "|" + START_WITH_BODY + "(?::[\\w./-]{1,64}){11}(?:" + COLOR + "|:"
            + LIKE_HAIR + "):\\d{2,3}:-?\\d{1,3})(?![\\w:])");

    public String write() {
        var look = appearance.look();
        boolean brows = look.browColor() != Look.MATCH_HAIR;
        boolean body = !look.body().equals(Body.AVERAGE);
        String code = String.join(":", body ? START_WITH_BODY : brows ? START_WITH_BROWS : START,
                race.name().toLowerCase(Locale.ROOT),
                part(appearance.hairStyle()), hex(appearance.hairColor()), hex(appearance.auraColor()),
                hex(look.skin()), look.eyes(), hex(look.eyeColor()), look.mouth(),
                part(look.outfit()), hex(look.mainColor()), hex(look.trimColor()));
        if (body) {
            return code + ":" + (brows ? hex(look.browColor()) : LIKE_HAIR) + ":" + look.body().height() + ":"
                    + look.body().build();
        }
        return brows ? code + ":" + hex(look.browColor()) : code;
    }

    /** Finds a code anywhere in the text, as people paste a whole message. Empty if there is none or a part is unknown. */
    public static Optional<CharacterCode> read(String text) {
        var match = PATTERN.matcher(text);
        if (!match.find()) {
            return Optional.empty();
        }
        String[] code = match.group().split(":");
        String[] parts = Arrays.copyOfRange(code, 1, code.length);
        int expected = switch (code[0]) {
            case START -> 11;
            case START_WITH_BROWS -> 12;
            default -> 14;
        };
        if (parts.length != expected) {
            return Optional.empty();
        }
        try {
            int brows = expected == 11 || parts[11].equals(LIKE_HAIR) ? Look.MATCH_HAIR : color(parts[11]);
            var body = expected < 14 ? Body.AVERAGE
                    : new Body(Integer.parseInt(parts[12]), Integer.parseInt(parts[13]));
            var look = new Look(color(parts[4]), parts[5], color(parts[6]), parts[7], name(parts[8]),
                    color(parts[9]), color(parts[10]), brows, body);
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
