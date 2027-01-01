package com.alex2k.dragonblocksuper.move;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import net.minecraft.resources.Identifier;

/**
 * A move's name and looks as one line of text to share, such as
 * {@code DBM1:ki_wave:aura:FFFFFF:lance:spiral:deep:Final Shine}. Levels are left out, as those have to be earned.
 */
public record MoveCode(Identifier move, String name, int color, int core, MoveTrim trim) {
    private static final String START = "DBM1";
    /** The name comes last and runs to the end of the line, since it may hold anything. */
    private static final Pattern PATTERN = Pattern.compile("\\b" + START
            + ":([\\w./-]{1,100}):(aura|[0-9A-Fa-f]{6}):([0-9A-Fa-f]{6}):([a-z]{1,20}):([a-z]{1,20}):([a-z]{1,20}):([^\\r\\n]*)");

    public static MoveCode of(PlayerMove own) {
        return new MoveCode(own.move(), own.name(), own.color(), own.core(), own.trim());
    }

    public String write() {
        // The mod's own moves need no namespace. A colon already separates the parts, so addons get a slash.
        String kind = move.getNamespace().equals(DragonBlockSuper.MODID) ? move.getPath()
                : move.getNamespace() + "/" + move.getPath();
        return String.join(":", START, kind, color == PlayerMove.AURA_COLOR ? "aura" : hex(color), hex(core),
                trim.form().key(), trim.trail().key(), trim.voice().key(), name);
    }

    /** Finds a code anywhere in the text. Empty if there is none or it cannot be used here. */
    public static Optional<MoveCode> read(String text) {
        var match = PATTERN.matcher(text);
        if (!match.find()) {
            return Optional.empty();
        }
        try {
            String kind = match.group(1);
            var own = Identifier.tryBuild(DragonBlockSuper.MODID, kind);
            var move = own != null && Moves.find(own).isPresent() ? own : Identifier.tryParse(kind.replaceFirst("/", ":"));
            if (move == null || Moves.find(move).isEmpty()) {
                return Optional.empty();
            }
            var trim = new MoveTrim(MoveTrim.Form.valueOf(match.group(4).toUpperCase(Locale.ROOT)),
                    MoveTrim.Trail.valueOf(match.group(5).toUpperCase(Locale.ROOT)),
                    MoveTrim.Voice.valueOf(match.group(6).toUpperCase(Locale.ROOT)));
            int color = match.group(2).equals("aura") ? PlayerMove.AURA_COLOR : Integer.parseInt(match.group(2), 16);
            return Optional.of(new MoveCode(move, PlayerMove.cleanName(match.group(7)), color,
                    Integer.parseInt(match.group(3), 16), trim));
        } catch (IllegalArgumentException unknown) {
            return Optional.empty();
        }
    }

    private static String hex(int rgb) {
        return String.format(Locale.ROOT, "%06X", rgb);
    }
}
