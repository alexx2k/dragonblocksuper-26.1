package com.alex2k.dragonblocksuper.player.ability;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.move.Move;
import com.alex2k.dragonblocksuper.move.Moves;
import com.alex2k.dragonblocksuper.network.AbilityEditsPayload;
import com.alex2k.dragonblocksuper.story.Quest;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Changes to moves and skills from data packs and addons: {@code data/<namespace>/move_edit/*.json} and
 * {@code skill_edit/*.json}. The server works them out on every load and sends the results, so menus show what really
 * happens. A file that makes no sense is reported in the log and left out.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class AbilityEdits extends SimplePreparableReloadListener<AbilityEdits.Files> {
    private record MoveEdit(Identifier move, int priority, boolean disable, Optional<NumberEdit> damage,
                            Optional<NumberEdit> kiCost, Optional<NumberEdit> cooldown, Optional<NumberEdit> charge,
                            Optional<NumberEdit> size, Optional<NumberEdit> reach,
                            Optional<NumberEdit> trainingPoints, Optional<NumberEdit> level) {
        static final Codec<MoveEdit> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Quest.NAME.fieldOf("move").forGetter(MoveEdit::move),
                Codec.INT.optionalFieldOf("priority", 0).forGetter(MoveEdit::priority),
                Codec.BOOL.optionalFieldOf("disable", false).forGetter(MoveEdit::disable),
                NumberEdit.CODEC.optionalFieldOf("damage").forGetter(MoveEdit::damage),
                NumberEdit.CODEC.optionalFieldOf("ki_cost").forGetter(MoveEdit::kiCost),
                NumberEdit.CODEC.optionalFieldOf("cooldown").forGetter(MoveEdit::cooldown),
                NumberEdit.CODEC.optionalFieldOf("charge").forGetter(MoveEdit::charge),
                NumberEdit.CODEC.optionalFieldOf("size").forGetter(MoveEdit::size),
                NumberEdit.CODEC.optionalFieldOf("reach").forGetter(MoveEdit::reach),
                NumberEdit.CODEC.optionalFieldOf("training_points").forGetter(MoveEdit::trainingPoints),
                NumberEdit.CODEC.optionalFieldOf("level").forGetter(MoveEdit::level)
        ).apply(instance, MoveEdit::new));

        Move apply(Move move) {
            return new Move(move.id(), move.shape(), whole(kiCost, move.kiCost()),
                    (float) NumberEdit.apply(damage, move.damage()), whole(cooldown, move.cooldownTicks()),
                    whole(charge, move.chargeTicks()), (float) NumberEdit.apply(size, move.size()),
                    (float) NumberEdit.apply(reach, move.reach()), whole(trainingPoints, move.learnCost()),
                    whole(level, move.unlockLevel()));
        }
    }

    private record SkillEdit(Identifier skill, int priority, boolean disable, Optional<NumberEdit> trainingPoints,
                             Optional<NumberEdit> level, Map<String, NumberEdit> settings) {
        static final Codec<SkillEdit> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Quest.NAME.fieldOf("skill").forGetter(SkillEdit::skill),
                Codec.INT.optionalFieldOf("priority", 0).forGetter(SkillEdit::priority),
                Codec.BOOL.optionalFieldOf("disable", false).forGetter(SkillEdit::disable),
                NumberEdit.CODEC.optionalFieldOf("training_points").forGetter(SkillEdit::trainingPoints),
                NumberEdit.CODEC.optionalFieldOf("level").forGetter(SkillEdit::level),
                Codec.unboundedMap(Codec.STRING, NumberEdit.CODEC).optionalFieldOf("settings", Map.of())
                        .forGetter(SkillEdit::settings)
        ).apply(instance, SkillEdit::new));
    }

    record Files(Map<Identifier, MoveEdit> moves, Map<Identifier, SkillEdit> skills) {
    }

    /**
     * What all edits come to.
     *
     * @param moves    edited moves, with every number worked out. The shape is the one each side registered
     * @param skills   edited skills
     * @param disabled moves and skills nobody can use or see for now
     * @param settings by skill, then by name
     */
    public record Result(List<MoveNumbers> moves, List<Ability> skills, Set<Identifier> disabled,
                         Map<Identifier, Map<String, Float>> settings) {
        public static final Result NONE = new Result(List.of(), List.of(), Set.of(), Map.of());
    }

    public record MoveNumbers(Identifier id, int kiCost, float damage, int cooldownTicks, int chargeTicks, float size,
                              float reach, int learnCost, int unlockLevel) {
        static MoveNumbers of(Move move) {
            return new MoveNumbers(move.id(), move.kiCost(), move.damage(), move.cooldownTicks(), move.chargeTicks(),
                    move.size(), move.reach(), move.learnCost(), move.unlockLevel());
        }

        public Move on(Move move) {
            return new Move(id, move.shape(), kiCost, damage, cooldownTicks, chargeTicks, size, reach, learnCost,
                    unlockLevel);
        }
    }

    private static volatile Result current = Result.NONE;

    private AbilityEdits() {
    }

    private static int whole(Optional<NumberEdit> edit, int value) {
        return (int) Math.clamp(Math.round(NumberEdit.apply(edit, value)), 0L, 1_000_000L);
    }

    @SubscribeEvent
    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "ability_edits"), new AbilityEdits());
    }

    /** Sent on joining and after /reload. */
    @SubscribeEvent
    public static void sync(OnDatapackSyncEvent event) {
        var payload = new AbilityEditsPayload(current);
        event.getRelevantPlayers().forEach(player -> PacketDistributor.sendToPlayer(player, payload));
        // A level may now be enough for something, and a move may be back.
        event.getRelevantPlayers().forEach(Abilities::grantBasics);
    }

    @Override
    protected Files prepare(ResourceManager manager, ProfilerFiller profiler) {
        var files = new Files(new HashMap<>(), new HashMap<>());
        var ops = makeConditionalOps(JsonOps.INSTANCE);
        SimpleJsonResourceReloadListener.scanDirectory(manager, FileToIdConverter.json("move_edit"), ops,
                MoveEdit.CODEC, files.moves());
        SimpleJsonResourceReloadListener.scanDirectory(manager, FileToIdConverter.json("skill_edit"), ops,
                SkillEdit.CODEC, files.skills());
        return files;
    }

    @Override
    protected void apply(Files files, ResourceManager manager, ProfilerFiller profiler) {
        var moves = new HashMap<Identifier, Move>();
        var skills = new HashMap<Identifier, Ability>();
        var disabled = new HashSet<Identifier>();
        var settings = new HashMap<Identifier, Map<String, Float>>();
        for (var entry : inOrder(files.moves(), MoveEdit::priority)) {
            MoveEdit edit = entry.getValue();
            Move move = moves.containsKey(edit.move()) ? moves.get(edit.move())
                    : Moves.registered(edit.move()).orElse(null);
            if (move == null) {
                skip("move", entry.getKey(), "there is no move " + edit.move());
                continue;
            }
            try {
                moves.put(move.id(), edit.apply(move));
                mark(disabled, move.id(), edit.disable());
            } catch (IllegalArgumentException problem) {
                skip("move", entry.getKey(), problem.getMessage());
            }
        }
        for (var entry : inOrder(files.skills(), SkillEdit::priority)) {
            SkillEdit edit = entry.getValue();
            Ability skill = skills.containsKey(edit.skill()) ? skills.get(edit.skill())
                    : Abilities.registered(edit.skill()).orElse(null);
            if (skill == null || skill.kind() != Ability.Kind.SKILL) {
                skip("skill", entry.getKey(), skill == null ? "there is no skill " + edit.skill()
                        : edit.skill() + " is a move, so it needs a move_edit file");
                continue;
            }
            skills.put(skill.id(), new Ability(skill.id(), skill.kind(), whole(edit.trainingPoints(), skill.cost()),
                    whole(edit.level(), skill.unlockLevel())));
            mark(disabled, skill.id(), edit.disable());
            edit.settings().forEach((name, change) -> SkillSetting.find(skill.id(), name).ifPresentOrElse(setting -> {
                var changed = settings.computeIfAbsent(skill.id(), id -> new HashMap<>());
                changed.put(name, (float) change.apply(changed.getOrDefault(name, setting.normal())));
            }, () -> skip("skill", entry.getKey(), skill.id() + " has no setting \"" + name + "\"")));
        }
        use(new Result(moves.values().stream().map(MoveNumbers::of).toList(), List.copyOf(skills.values()),
                Set.copyOf(disabled), settings));
        if (!files.moves().isEmpty() || !files.skills().isEmpty()) {
            DragonBlockSuper.LOGGER.info("Loaded {} move edits and {} skill edits", files.moves().size(),
                    files.skills().size());
        }
    }

    private static void mark(Set<Identifier> disabled, Identifier id, boolean disable) {
        if (disable) {
            disabled.add(id);
        }
    }

    /** The lowest priority first, so the highest has the last word. */
    private static <T> List<Map.Entry<Identifier, T>> inOrder(Map<Identifier, T> files,
                                                              java.util.function.ToIntFunction<T> priority) {
        var list = new ArrayList<>(files.entrySet());
        list.sort(Comparator.comparingInt((Map.Entry<Identifier, T> entry) -> priority.applyAsInt(entry.getValue()))
                .thenComparing(Map.Entry::getKey));
        return list;
    }

    private static void skip(String kind, Identifier file, String why) {
        DragonBlockSuper.LOGGER.error("Skipped {} edit {}: {}", kind, file, why);
    }

    /** Puts the server's results in place, on the server or on a client that was sent them. */
    public static synchronized void use(Result result) {
        current = result;
        for (SkillSetting setting : SkillSetting.all()) {
            setting.set(result.settings().getOrDefault(setting.skill(), Map.of())
                    .getOrDefault(setting.name(), setting.normal()));
        }
        Moves.refresh();
        Abilities.refresh();
    }

    public static Result current() {
        return current;
    }
}
