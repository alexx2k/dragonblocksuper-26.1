package com.alex2k.dragonblocksuper.story;

import com.mojang.serialization.Codec;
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
 * Where one player is in the story. Saved, kept on death, and synced to its owner only.
 *
 * @param step  index of the current step, from 0
 * @param count how much of the current step is done, for steps that count something
 */
public record StoryProgress(Optional<Identifier> quest, int step, int count, List<Identifier> completed) {
    public static final StoryProgress EMPTY = new StoryProgress(Optional.empty(), 0, 0, List.of());

    public static final MapCodec<StoryProgress> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Identifier.CODEC.optionalFieldOf("quest").forGetter(StoryProgress::quest),
            Codec.INT.optionalFieldOf("step", 0).forGetter(StoryProgress::step),
            Codec.INT.optionalFieldOf("count", 0).forGetter(StoryProgress::count),
            Identifier.CODEC.listOf().optionalFieldOf("completed", List.of()).forGetter(StoryProgress::completed)
    ).apply(instance, StoryProgress::new));

    public static final StreamCodec<ByteBuf, StoryProgress> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(Identifier.STREAM_CODEC), StoryProgress::quest,
            ByteBufCodecs.VAR_INT, StoryProgress::step,
            ByteBufCodecs.VAR_INT, StoryProgress::count,
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), StoryProgress::completed,
            StoryProgress::new);

    public boolean isOn(Identifier id, int index) {
        return step == index && quest.filter(id::equals).isPresent();
    }

    StoryProgress at(Identifier id, int index) {
        return new StoryProgress(Optional.of(id), index, 0, completed);
    }

    StoryProgress withCount(int value) {
        return new StoryProgress(quest, step, value, completed);
    }

    /** Ends the current quest. The next one is chosen separately. */
    StoryProgress complete(Identifier id) {
        var done = new ArrayList<>(completed);
        if (!done.contains(id)) {
            done.add(id);
        }
        return new StoryProgress(Optional.empty(), 0, 0, List.copyOf(done));
    }
}
