package com.alex2k.dragonblocksuper.player.ability;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/** What one player has been taught, and which of those they have learned. Saved, and synced to its owner only. */
public record AbilityBook(List<Identifier> taught, List<Identifier> learned) {
    public static final AbilityBook EMPTY = new AbilityBook(List.of(), List.of());

    public static final MapCodec<AbilityBook> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Identifier.CODEC.listOf().fieldOf("taught").forGetter(AbilityBook::taught),
            Identifier.CODEC.listOf().fieldOf("learned").forGetter(AbilityBook::learned)
    ).apply(instance, AbilityBook::new));

    public static final StreamCodec<ByteBuf, AbilityBook> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), AbilityBook::taught,
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), AbilityBook::learned,
            AbilityBook::new);

    public boolean knows(Ability ability) {
        return taught.contains(ability.id());
    }

    public boolean has(Ability ability) {
        return learned.contains(ability.id());
    }

    AbilityBook teach(Ability ability) {
        return knows(ability) ? this : new AbilityBook(with(taught, ability.id()), learned);
    }

    AbilityBook learn(Ability ability) {
        return has(ability) ? this : new AbilityBook(taught, with(learned, ability.id()));
    }

    AbilityBook forget(Ability ability) {
        return new AbilityBook(without(taught, ability.id()), without(learned, ability.id()));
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
