package com.alex2k.dragonblocksuper.story;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

/**
 * The server's quests, from this mod, data packs and addons, with every {@link QuestEdit} made. {@code /reload} reads
 * them again. A file that makes no sense is reported in the log and left out, so one addon cannot break the story.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class Quests extends SimplePreparableReloadListener<Quests.Files> {
    record Files(Map<Identifier, JsonElement> quests, Map<Identifier, QuestEdit> edits) {
    }

    // The lowest order, then this mod's story, then addons by name.
    private static final Comparator<Map.Entry<Identifier, Quest>> ORDER = Comparator
            .comparingInt((Map.Entry<Identifier, Quest> entry) -> entry.getValue().order())
            .thenComparing(entry -> !entry.getKey().getNamespace().equals(DragonBlockSuper.MODID))
            .thenComparing(Map.Entry::getKey);

    private static volatile Map<Identifier, Quest> all = Map.of();
    private static volatile Map<Identifier, Quest> disabled = Map.of();

    private Quests() {
    }

    @SubscribeEvent
    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "quests"), new Quests());
    }

    @Override
    protected Files prepare(ResourceManager manager, ProfilerFiller profiler) {
        var files = new Files(new HashMap<>(), new HashMap<>());
        var ops = makeConditionalOps(JsonOps.INSTANCE);
        SimpleJsonResourceReloadListener.scanDirectory(manager, FileToIdConverter.json("quest"), ops,
                ExtraCodecs.JSON, files.quests());
        SimpleJsonResourceReloadListener.scanDirectory(manager, FileToIdConverter.json("quest_edit"), ops,
                QuestEdit.CODEC, files.edits());
        return files;
    }

    @Override
    protected void apply(Files files, ResourceManager manager, ProfilerFiller profiler) {
        var sources = new HashMap<Identifier, JsonObject>();
        var quests = new HashMap<Identifier, Quest>();
        files.quests().forEach((id, json) -> {
            if (json.isJsonObject()) {
                QuestEdit.nameSteps(json.getAsJsonObject());
            }
            read(json).ifSuccess(quest -> {
                sources.put(id, json.getAsJsonObject());
                quests.put(id, quest);
            }).ifError(error -> DragonBlockSuper.LOGGER.error("Couldn't read quest {}: {}", id, error.message()));
        });

        var off = new HashMap<Identifier, Quest>();
        var edits = new ArrayList<>(files.edits().entrySet());
        edits.sort(Comparator.comparingInt((Map.Entry<Identifier, QuestEdit> entry) -> entry.getValue().priority())
                .thenComparing(Map.Entry::getKey));
        int made = 0;
        for (var entry : edits) {
            QuestEdit edit = entry.getValue();
            try {
                if (!sources.containsKey(edit.quest())) {
                    throw new IllegalArgumentException("there is no quest " + edit.quest());
                }
                var changed = edit.apply(sources.get(edit.quest()), entry.getKey().getNamespace());
                var quest = read(changed).getOrThrow(IllegalArgumentException::new);
                sources.put(edit.quest(), changed);
                quests.put(edit.quest(), quest);
                if (edit.disable()) {
                    off.put(edit.quest(), quest);
                }
                made++;
            } catch (RuntimeException problem) {
                DragonBlockSuper.LOGGER.error("Skipped quest edit {}: {}", entry.getKey(), problem.getMessage());
            }
        }
        quests.keySet().removeAll(off.keySet());
        quests.forEach((id, quest) -> quest.requires().stream()
                .filter(needed -> !quests.containsKey(needed) && !off.containsKey(needed))
                .forEach(needed -> DragonBlockSuper.LOGGER.warn("Quest {} can never start: there is no quest {}", id,
                        needed)));

        var sorted = new LinkedHashMap<Identifier, Quest>();
        quests.entrySet().stream().sorted(ORDER).forEach(entry -> sorted.put(entry.getKey(), entry.getValue()));
        disabled = Map.copyOf(off);
        all = sorted;
        DragonBlockSuper.LOGGER.info("Loaded {} quests and {} quest edits", sorted.size(), made);
    }

    private static DataResult<Quest> read(JsonElement json) {
        return Quest.CODEC.parse(JsonOps.INSTANCE, json);
    }

    /** Quests that an edit took out and that would be open now. They count as done, so the story goes on. */
    static List<Identifier> passed(List<Identifier> completed) {
        return disabled.entrySet().stream().filter(entry -> !completed.contains(entry.getKey())
                && completed.containsAll(entry.getValue().requires())).map(Map.Entry::getKey).sorted().toList();
    }

    static boolean isDisabled(Identifier id) {
        return disabled.containsKey(id);
    }

    public static Map<Identifier, Quest> all() {
        return all;
    }

    public static Optional<Quest> find(Identifier id) {
        return Optional.ofNullable(all.get(id));
    }

    /** The first unfinished quest whose requirements are met. */
    static Optional<Identifier> next(List<Identifier> completed) {
        return all.entrySet().stream()
                .filter(entry -> !completed.contains(entry.getKey())
                        && completed.containsAll(entry.getValue().requires()))
                .map(Map.Entry::getKey).findFirst();
    }

    /** Everything that has to be finished before a quest, earliest first. */
    static List<Identifier> before(Identifier id) {
        var found = new ArrayList<Identifier>();
        collect(id, found);
        found.remove(id);
        return List.copyOf(found);
    }

    private static void collect(Identifier id, List<Identifier> found) {
        if (!found.contains(id)) {
            // Added first, so a circle of requirements ends here, then moved behind its requirements.
            found.add(id);
            find(id).or(() -> Optional.ofNullable(disabled.get(id)))
                    .ifPresent(quest -> quest.requires().forEach(required -> collect(required, found)));
            found.remove(id);
            found.add(id);
        }
    }
}
