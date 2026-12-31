package com.alex2k.dragonblocksuper.story;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

/** The server's quests, from this mod, data packs and addons. {@code /reload} reads them again. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class Quests extends SimpleJsonResourceReloadListener<Quest> {
    // This mod's story comes first, then addons by name.
    private static final Comparator<Identifier> ORDER = Comparator
            .comparing((Identifier id) -> !id.getNamespace().equals(DragonBlockSuper.MODID))
            .thenComparing(Comparator.naturalOrder());

    private static volatile Map<Identifier, Quest> all = Map.of();

    private Quests() {
        super(Quest.CODEC, FileToIdConverter.json("quest"));
    }

    @SubscribeEvent
    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "quests"), new Quests());
    }

    @Override
    protected void apply(Map<Identifier, Quest> loaded, ResourceManager manager, ProfilerFiller profiler) {
        var sorted = new LinkedHashMap<Identifier, Quest>();
        loaded.keySet().stream().sorted(ORDER).forEach(id -> sorted.put(id, loaded.get(id)));
        all = sorted;
        DragonBlockSuper.LOGGER.info("Loaded {} quests", sorted.size());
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
            find(id).ifPresent(quest -> quest.requires().forEach(required -> collect(required, found)));
            found.remove(id);
            found.add(id);
        }
    }
}
