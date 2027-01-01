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
 * @param name  the name of that step, which finds it again if an edit moved it. Empty in older saves
 * @param count how much of the current step is done, for steps that count something
 */
public record StoryProgress(Optional<Identifier> quest, int step, String name, int count,
                            List<Identifier> completed) {
    public static final StoryProgress EMPTY = new StoryProgress(Optional.empty(), 0, "", 0, List.of());

    public static final MapCodec<StoryProgress> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Identifier.CODEC.optionalFieldOf("quest").forGetter(StoryProgress::quest),
            Codec.INT.optionalFieldOf("step", 0).forGetter(StoryProgress::step),
            Codec.STRING.optionalFieldOf("step_name", "").forGetter(StoryProgress::name),
            Codec.INT.optionalFieldOf("count", 0).forGetter(StoryProgress::count),
            Identifier.CODEC.listOf().optionalFieldOf("completed", List.of()).forGetter(StoryProgress::completed)
    ).apply(instance, StoryProgress::new));

    public static final StreamCodec<ByteBuf, StoryProgress> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(Identifier.STREAM_CODEC), StoryProgress::quest,
            ByteBufCodecs.VAR_INT, StoryProgress::step,
            ByteBufCodecs.STRING_UTF8, StoryProgress::name,
            ByteBufCodecs.VAR_INT, StoryProgress::count,
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), StoryProgress::completed,
            StoryProgress::new);

    public boolean isOn(Identifier id, int index) {
        return step == index && quest.filter(id::equals).isPresent();
    }

    /** Whether a step of the player's current quest is behind them. */
    public boolean isPast(Quest current, String name) {
        return step > current.indexOf(name);
    }

    StoryProgress at(Identifier id, int index) {
        return new StoryProgress(Optional.of(id), index, Quests.find(id).filter(quest -> index < quest.steps().size())
                .map(quest -> quest.steps().get(index).name()).orElse(""), 0, completed);
    }

    /** The same place after the quest was edited. Someone on a step that is gone goes on with what follows it. */
    StoryProgress within(Quest current) {
        // Before steps had names, they were simply counted.
        int found = current.indexOf(name.isEmpty() ? "step" + (step + 1) : name);
        int index = Math.clamp(found < 0 ? step : found, 0, current.steps().size() - 1);
        String known = current.steps().get(index).name();
        return index == step && known.equals(name) ? this
                : new StoryProgress(quest, index, known, found < 0 ? 0 : count, completed);
    }

    /** Between quests, without having finished the last one. */
    StoryProgress idle() {
        return new StoryProgress(Optional.empty(), 0, "", 0, completed);
    }

    /** Counts a quest as done without touching the current one. */
    StoryProgress skip(Identifier id) {
        var done = new ArrayList<>(completed);
        done.addFirst(id);
        return new StoryProgress(quest, step, name, count, List.copyOf(done));
    }

    StoryProgress withCount(int value) {
        return new StoryProgress(quest, step, name, value, completed);
    }

    /** Ends the current quest. The next one is chosen separately. */
    StoryProgress complete(Identifier id) {
        var done = new ArrayList<>(completed);
        if (!done.contains(id)) {
            done.add(id);
        }
        return new StoryProgress(Optional.empty(), 0, "", 0, List.copyOf(done));
    }
}
