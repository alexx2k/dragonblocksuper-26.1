package com.alex2k.dragonblocksuper.player.ability;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * What one player has been taught, and which of those they have learned. Saved, and synced to its owner only.
 *
 * @param seen what they have watched someone do, known to the server only. Empty in saves from before that counted
 */
public record AbilityBook(List<Identifier> taught, List<Identifier> learned, Optional<List<Identifier>> seen) {
    public static final AbilityBook EMPTY = new AbilityBook(List.of(), List.of(), Optional.empty());

    public static final MapCodec<AbilityBook> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Identifier.CODEC.listOf().fieldOf("taught").forGetter(AbilityBook::taught),
            Identifier.CODEC.listOf().fieldOf("learned").forGetter(AbilityBook::learned),
            Identifier.CODEC.listOf().optionalFieldOf("seen").forGetter(AbilityBook::seen)
    ).apply(instance, AbilityBook::new));

    public static final StreamCodec<ByteBuf, AbilityBook> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), AbilityBook::taught,
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), AbilityBook::learned,
            (taught, learned) -> new AbilityBook(taught, learned, Optional.empty()));

    public boolean knows(Ability ability) {
        return taught.contains(ability.id());
    }

    public boolean has(Ability ability) {
        return learned.contains(ability.id());
    }

    public boolean saw(Identifier ability) {
        return seen.orElse(List.of()).contains(ability);
    }

    AbilityBook see(Identifier ability) {
        return saw(ability) ? this : new AbilityBook(taught, learned, Optional.of(with(seen.orElse(List.of()), ability)));
    }

    /** Being taught something includes being shown it. */
    AbilityBook teach(Ability ability) {
        return knows(ability) ? this : new AbilityBook(with(taught, ability.id()), learned, seen).see(ability.id());
    }

    AbilityBook learn(Ability ability) {
        return has(ability) ? this : new AbilityBook(taught, with(learned, ability.id()), seen);
    }

    AbilityBook forget(Ability ability) {
        return new AbilityBook(without(taught, ability.id()), without(learned, ability.id()),
                seen.map(list -> without(list, ability.id())));
    }

    private static List<Identifier> with(List<Identifier> list, Identifier id) {
        var copy = new ArrayList<>(list);
        copy.add(id);
        return List.copyOf(copy);
    }

    private static List<Identifier> without(List<Identifier> list, Identifier id) {
        return list.stream().filter(entry -> !entry.equals(id)).toList();
    }
}
