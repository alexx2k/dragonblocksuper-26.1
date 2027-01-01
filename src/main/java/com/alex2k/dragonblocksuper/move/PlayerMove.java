package com.alex2k.dragonblocksuper.move;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * One player's own version of a move.
 *
 * @param key   identifies it among this player's moves
 * @param name  empty for the move's normal name
 * @param color flame RGB, or {@link #AURA_COLOR} to match the player's aura
 * @param core  RGB of the bright middle
 * @param trim  its shape, trail and sound
 */
public record PlayerMove(int key, Identifier move, String name, int color, int core, int power, int size, int focus,
                         MoveTrim trim) {
    public static final int AURA_COLOR = -1;
    public static final int WHITE = 0xFFFFFF;
    public static final int MAX_NAME = 24;
    public static final int MAX_LEVEL = 10;

    /** What can be levelled up. */
    public enum Upgrade {
        POWER, SIZE, FOCUS;

        public static final StreamCodec<ByteBuf, Upgrade> STREAM_CODEC =
                ByteBufCodecs.idMapper(index -> values()[Math.clamp(index, 0, values().length - 1)], Upgrade::ordinal);
    }

    public static final Codec<PlayerMove> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("key").forGetter(PlayerMove::key),
            Identifier.CODEC.fieldOf("move").forGetter(PlayerMove::move),
            Codec.STRING.optionalFieldOf("name", "").forGetter(PlayerMove::name),
            Codec.INT.optionalFieldOf("color", AURA_COLOR).forGetter(PlayerMove::color),
            Codec.INT.optionalFieldOf("core", WHITE).forGetter(PlayerMove::core),
            Codec.INT.optionalFieldOf("power", 0).forGetter(PlayerMove::power),
            Codec.INT.optionalFieldOf("size", 0).forGetter(PlayerMove::size),
            Codec.INT.optionalFieldOf("focus", 0).forGetter(PlayerMove::focus),
            MoveTrim.CODEC.optionalFieldOf("trim", MoveTrim.CLASSIC).forGetter(PlayerMove::trim)
    ).apply(instance, PlayerMove::new));

    public static final StreamCodec<ByteBuf, PlayerMove> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PlayerMove::key,
            Identifier.STREAM_CODEC, PlayerMove::move,
            ByteBufCodecs.STRING_UTF8, PlayerMove::name,
            ByteBufCodecs.INT, PlayerMove::color,
            ByteBufCodecs.INT, PlayerMove::core,
            ByteBufCodecs.VAR_INT, PlayerMove::power,
            ByteBufCodecs.VAR_INT, PlayerMove::size,
            ByteBufCodecs.VAR_INT, PlayerMove::focus,
            MoveTrim.STREAM_CODEC, PlayerMove::trim,
            PlayerMove::new);

    public PlayerMove {
        power = Math.clamp(power, 0, MAX_LEVEL);
        size = Math.clamp(size, 0, MAX_LEVEL);
        focus = Math.clamp(focus, 0, MAX_LEVEL);
    }

    public static PlayerMove basic(int key, Identifier move) {
        return new PlayerMove(key, move, "", AURA_COLOR, WHITE, 0, 0, 0, MoveTrim.CLASSIC);
    }

    public Component displayName() {
        return name.isEmpty() ? Component.translatable("ability." + move.getNamespace() + "." + move.getPath())
                : Component.literal(name);
    }

    public int level(Upgrade upgrade) {
        return switch (upgrade) {
            case POWER -> power;
            case SIZE -> size;
            case FOCUS -> focus;
        };
    }

    PlayerMove raised(Upgrade upgrade) {
        return new PlayerMove(key, move, name, color, core,
                power + (upgrade == Upgrade.POWER ? 1 : 0),
                size + (upgrade == Upgrade.SIZE ? 1 : 0),
                focus + (upgrade == Upgrade.FOCUS ? 1 : 0), trim);
    }

    public PlayerMove styled(String name, int color, int core, MoveTrim trim) {
        return new PlayerMove(key, move, name, color, core, power, size, focus, trim);
    }

    /** Training Points for the next level. */
    public static int upgradeCost(int level) {
        return 40 + 25 * level;
    }

    /** Everything spent on this move so far. Deleting it gives this back. */
    public int invested() {
        int total = 0;
        for (Upgrade upgrade : Upgrade.values()) {
            for (int level = 0; level < level(upgrade); level++) {
                total += upgradeCost(level);
            }
        }
        return total;
    }

    /** Only the owner ever sees a name, but keep it to plain printable text. */
    public static String cleanName(String name) {
        var clean = new StringBuilder();
        name.codePoints().filter(c -> c != '§' && !Character.isISOControl(c) && Character.isDefined(c))
                .forEach(clean::appendCodePoint);
        String text = clean.toString().strip();
        return text.length() > MAX_NAME ? text.substring(0, MAX_NAME).strip() : text;
    }
}
