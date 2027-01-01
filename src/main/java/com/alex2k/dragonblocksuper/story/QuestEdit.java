package com.alex2k.dragonblocksuper.story;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;

/**
 * A change to someone else's quest, read from {@code data/<namespace>/quest_edit/<path>.json}. It works on the quest's
 * file before that is read, so an edit can touch anything a quest file can say, and several can change one quest.
 *
 * @param priority   the lowest goes first, so the highest has the last word
 * @param disable    takes the quest out of the story. Whatever needed it goes on as if it was done
 * @param set        fields of the quest to change, see {@link #merge}
 * @param addRewards added to what the quest pays already
 */
record QuestEdit(Identifier quest, int priority, boolean disable, Optional<JsonObject> set, List<StepEdit> steps,
                 Optional<JsonObject> addRewards) {
    private static final Codec<JsonObject> OBJECT = ExtraCodecs.JSON.comapFlatMap(json -> json.isJsonObject()
            ? DataResult.success(json.getAsJsonObject()) : DataResult.error(() -> "Not an object: " + json), json -> json);

    static final Codec<QuestEdit> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Quest.NAME.fieldOf("quest").forGetter(QuestEdit::quest),
            Codec.INT.optionalFieldOf("priority", 0).forGetter(QuestEdit::priority),
            Codec.BOOL.optionalFieldOf("disable", false).forGetter(QuestEdit::disable),
            OBJECT.optionalFieldOf("set").forGetter(QuestEdit::set),
            StepEdit.CODEC.listOf().optionalFieldOf("steps", List.of()).forGetter(QuestEdit::steps),
            OBJECT.optionalFieldOf("add_rewards").forGetter(QuestEdit::addRewards)
    ).apply(instance, QuestEdit::new));

    /**
     * One of: {@code before} or {@code after} a step, put in {@code step}. {@code replace} a step with {@code step}.
     * {@code change} only what {@code with} says. {@code remove} it.
     */
    record StepEdit(Optional<String> before, Optional<String> after, Optional<String> replace, Optional<String> change,
                    Optional<String> remove, Optional<JsonObject> step, Optional<JsonObject> with) {
        static final Codec<StepEdit> CODEC = RecordCodecBuilder.<StepEdit>create(instance -> instance.group(
                Codec.STRING.optionalFieldOf("before").forGetter(StepEdit::before),
                Codec.STRING.optionalFieldOf("after").forGetter(StepEdit::after),
                Codec.STRING.optionalFieldOf("replace").forGetter(StepEdit::replace),
                Codec.STRING.optionalFieldOf("change").forGetter(StepEdit::change),
                Codec.STRING.optionalFieldOf("remove").forGetter(StepEdit::remove),
                OBJECT.optionalFieldOf("step").forGetter(StepEdit::step),
                OBJECT.optionalFieldOf("with").forGetter(StepEdit::with)
        ).apply(instance, StepEdit::new)).validate(StepEdit::check);

        private DataResult<StepEdit> check() {
            if (Stream.of(before, after, replace, change, remove).filter(Optional::isPresent).count() != 1) {
                return DataResult.error(() -> "A step edit needs exactly one of before, after, replace, change or remove");
            }
            if (remove.isEmpty() && change.isEmpty() == step.isEmpty()) {
                return DataResult.error(() -> change.isPresent() ? "\"change\" needs \"with\", not \"step\""
                        : "This step edit needs \"step\"");
            }
            return change.isPresent() && with.isEmpty() ? DataResult.error(() -> "\"change\" needs \"with\"")
                    : DataResult.success(this);
        }
    }

    /**
     * Gives back the quest's file with this edit made. The original stays as it was.
     *
     * @param owner namespace of the edit, which goes in front of the names of new steps
     * @throws IllegalArgumentException if a step it talks about is not there
     */
    JsonObject apply(JsonObject original, String owner) {
        var file = original.deepCopy();
        set.ifPresent(changes -> {
            if (changes.has("steps")) {
                throw new IllegalArgumentException("\"set\" cannot change steps. Use the edit's own \"steps\" list");
            }
            merge(file, changes);
        });
        addRewards.ifPresent(extra -> addRewards(file, extra));
        var list = file.getAsJsonArray("steps");
        for (StepEdit edit : steps) {
            String target = Stream.of(edit.before(), edit.after(), edit.replace(), edit.change(), edit.remove())
                    .flatMap(Optional::stream).findFirst().orElseThrow();
            int at = find(list, target);
            if (edit.remove().isPresent()) {
                list.remove(at);
            } else if (edit.change().isPresent()) {
                if (edit.with().orElseThrow().has("name")) {
                    throw new IllegalArgumentException("A step keeps its name, \"" + target + "\"");
                }
                merge(list.get(at).getAsJsonObject(), edit.with().orElseThrow());
            } else {
                var step = edit.step().orElseThrow().deepCopy();
                if (step.has("name")) {
                    step.addProperty("name", owner + "." + step.get("name").getAsString());
                } else if (edit.replace().isPresent()) {
                    step.addProperty("name", target);
                } else {
                    throw new IllegalArgumentException("A new step needs a \"name\"");
                }
                if (edit.replace().isPresent()) {
                    list.set(at, step);
                } else {
                    insert(list, edit.before().isPresent() ? at : at + 1, step);
                }
            }
        }
        return file;
    }

    /** Writes down the names that steps without one get from their place, before anything moves. */
    static void nameSteps(JsonObject quest) {
        if (quest.get("steps") instanceof JsonArray list) {
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i) instanceof JsonObject step && !step.has("name")) {
                    step.addProperty("name", "step" + (i + 1));
                }
            }
        }
    }

    private static int find(JsonArray list, String name) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i) instanceof JsonObject step && step.has("name") && step.get("name").getAsString().equals(name)) {
                return i;
            }
        }
        throw new IllegalArgumentException("There is no step \"" + name + "\"");
    }

    private static void insert(JsonArray list, int index, JsonElement element) {
        list.add(element);
        for (int i = list.size() - 1; i > index; i--) {
            list.set(i, list.get(i - 1));
        }
        list.set(index, element);
    }

    /** As in JSON Merge Patch: objects are merged, null takes a field out, and anything else replaces it. */
    private static void merge(JsonObject into, JsonObject changes) {
        for (Map.Entry<String, JsonElement> change : changes.entrySet()) {
            if (change.getValue().isJsonNull()) {
                into.remove(change.getKey());
            } else if (change.getValue() instanceof JsonObject inner) {
                if (!(into.get(change.getKey()) instanceof JsonObject)) {
                    into.add(change.getKey(), new JsonObject());
                }
                merge(into.getAsJsonObject(change.getKey()), inner);
            } else {
                into.add(change.getKey(), change.getValue().deepCopy());
            }
        }
    }

    private static void addRewards(JsonObject quest, JsonObject extra) {
        if (!(quest.get("rewards") instanceof JsonObject)) {
            quest.add("rewards", new JsonObject());
        }
        var rewards = quest.getAsJsonObject("rewards");
        extra.entrySet().forEach(entry -> {
            JsonElement before = rewards.get(entry.getKey());
            if (entry.getValue() instanceof JsonArray more) {
                var all = before instanceof JsonArray some ? some : new JsonArray();
                all.addAll(more.deepCopy());
                rewards.add(entry.getKey(), all);
            } else {
                rewards.addProperty(entry.getKey(), entry.getValue().getAsInt() + (before == null ? 0 : before.getAsInt()));
            }
        });
    }
}
