package com.alex2k.dragonblocksuper.story;

import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.ServerConfig;
import com.alex2k.dragonblocksuper.compat.Accessories;
import com.alex2k.dragonblocksuper.item.ModItems;
import com.alex2k.dragonblocksuper.move.Moves;
import com.alex2k.dragonblocksuper.network.ChapterResultsPayload;
import com.alex2k.dragonblocksuper.network.DialoguePayload;
import com.alex2k.dragonblocksuper.network.PlayerDataSync;
import com.alex2k.dragonblocksuper.party.Parties;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.data.Race;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.alex2k.dragonblocksuper.player.progression.AttributeProgressionService;
import com.alex2k.dragonblocksuper.player.progression.AttributeType;
import com.alex2k.dragonblocksuper.player.progression.Feats;
import com.alex2k.dragonblocksuper.player.weight.TrainingWeights;
import com.alex2k.dragonblocksuper.story.encounter.Encounters;
import com.alex2k.dragonblocksuper.story.entity.Nimbus;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntFunction;
import java.util.stream.IntStream;
import com.alex2k.dragonblocksuper.DragonBlockSuper;
import net.neoforged.neoforge.common.NeoForge;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The server rules of the story. Every step ends in {@link #finishStep}, which first checks that the player is still on
 * that step, then moves them on, then pays. So nothing can pay twice, however often it is asked for.
 */
public final class Story {
    private static final Identifier FIRST_LESSON = StorySites.id("ch1/first_lesson");
    private static final Identifier RADAR_GIRL = StorySites.id("ch1/radar_girl");
    /** The end of Chapter 1. For the newest chapter see {@link Chapter#last}. */
    public static final Identifier FINALE = Chapter.of(1).finale();
    public static final Identifier WISH = StorySites.id("ch1/emperors_wish");
    private static final Identifier MOUNTAIN = StorySites.id("ch1/fire_mountain");
    private static final Identifier TURTLE_HERMIT = StorySites.id("ch1/turtle_hermit");
    private static final Identifier MARKED_STONE = StorySites.id("ch2/marked_stone");
    private static final Identifier SAIYAN_ASIDE = StorySites.id("you");
    private static final Identifier ROSHI = StorySites.id("master_roshi");
    private static final double TALK_RANGE = 10;
    private static final double SHARE_RANGE = 48;

    private enum Kind { TALK, DELIVER, SHOW, PLAIN }

    /** Dialogue a player has open. Only the server's own record of it counts when the client says it was closed. */
    private record Dialogue(int id, Kind kind, Identifier quest, int step, StoryNpc npc) {
    }

    private static final Map<UUID, Dialogue> OPEN = new HashMap<>();
    private static int nextDialogue;
    /** The day Roshi last asked someone to do his chores. Once a day is enough. */
    private static final Map<UUID, Long> ASKED = new HashMap<>();

    private Story() {
    }

    public static StoryProgress progress(Player player) {
        return player.getExistingData(ModAttachments.STORY).orElse(StoryProgress.EMPTY);
    }

    private static void save(ServerPlayer player, StoryProgress progress) {
        player.setData(ModAttachments.STORY, progress);
    }

    private static boolean canPlay(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator()
                && player.getData(ModAttachments.CHARACTER_APPEARANCE).created();
    }

    /** Begins the next quest for a character without one: a new one, one from before the story, or after an update. */
    public static void refresh(ServerPlayer player) {
        var progress = progress(player);
        if (!player.getData(ModAttachments.CHARACTER_APPEARANCE).created()) {
            return;
        }
        if (!progress.completed().contains(FIRST_LESSON) && (progress.completed().contains(RADAR_GIRL)
                || progress.quest().filter(RADAR_GIRL::equals).isPresent())) {
            // From before the lesson was part of the story. Roshi makes up for it at Kame House.
            progress = progress.skip(FIRST_LESSON);
            save(player, progress);
        }
        var quest = progress.quest().flatMap(Quests::find);
        // One that an edit took out, or whose addon is gone, must not hold up the rest. This mod's own wait: their
        // file may only be broken for now.
        boolean free = progress.quest().isEmpty() || quest.isEmpty() && progress.quest().filter(id ->
                Quests.isDisabled(id) || !id.getNamespace().equals(DragonBlockSuper.MODID)).isPresent();
        var next = free ? startNext(progress) : quest.map(progress::within).orElse(progress);
        if (!next.equals(progress)) {
            save(player, next);
        }
    }

    private static StoryProgress startNext(StoryProgress progress) {
        for (var passed = Quests.passed(progress.completed()); !passed.isEmpty();
                passed = Quests.passed(progress.completed())) {
            for (Identifier id : passed) {
                progress = progress.complete(id);
            }
        }
        return next(progress);
    }

    private static StoryProgress next(StoryProgress progress) {
        return Quests.next(progress.completed()).map(id -> progress.at(id, 0)).orElse(progress.quest().isEmpty() ? progress : progress.idle());
    }

    private static Optional<Quest> current(StoryProgress progress) {
        // A changed data pack may have dropped the quest or shortened it. Progress waits, untouched.
        return progress.quest().flatMap(Quests::find)
                .filter(quest -> progress.step() >= 0 && progress.step() < quest.steps().size());
    }

    /** Whether Roshi still has something to show this player where they arrived. */
    static boolean needsFirstLesson(ServerPlayer player) {
        return progress(player).quest().filter(FIRST_LESSON::equals).isPresent();
    }

    /** Whether the player has watched Roshi put out the fire, and with it the Ki Wave. */
    public static boolean sawKiWave(Player player) {
        var progress = progress(player);
        return progress.completed().contains(MOUNTAIN) || progress.quest().filter(MOUNTAIN::equals).flatMap(Quests::find)
                .filter(quest -> progress.isPast(quest, "step4")).isPresent();
    }

    /** Whether the Great Ape is beaten for this player, so Goku and Bulma have left the cell. */
    public static boolean isPastApe(StoryProgress progress, Optional<Quest> finale) {
        return progress.completed().contains(FINALE) || progress.quest().filter(FINALE::equals).isPresent()
                && finale.filter(quest -> progress.isPast(quest, "step2")).isPresent();
    }

    static boolean needsProp(ServerPlayer player, Identifier site) {
        var progress = progress(player);
        return current(progress).map(quest -> quest.steps().get(progress.step()))
                .filter(step -> step.type() == Quest.Type.INTERACT)
                .flatMap(Quest.Step::site).filter(site::equals).isPresent();
    }

    // Talking

    /** A player used a character. */
    public static void interact(ServerPlayer player, StoryNpc npc) {
        if (!canPlay(player) || npc.site() == null || npc.isRemoved() || npc.level() != player.level()
                || player.distanceTo(npc) > TALK_RANGE) {
            return;
        }
        // Players at different points of the story see some characters in different places.
        if (!Cast.isHere(npc.site(), npc.npcId(), progress(player), Quests::find)) {
            return;
        }
        var progress = progress(player);
        var quest = current(progress).orElse(null);
        if (quest != null) {
            Identifier id = progress.quest().orElseThrow();
            int index = progress.step();
            var step = quest.steps().get(index);
            boolean here = step.site().isEmpty() || step.site().get().equals(npc.site());
            if (here && step.npc().filter(npc.npcId()::equals).isPresent()) {
                if (step.type() == Quest.Type.INTERACT) {
                    finishStep(player, id, index, true);
                    if (npc instanceof Nimbus) {
                        Nimbus.summon(player);
                    }
                    return;
                }
                if (step.type() == Quest.Type.TALK) {
                    open(player, Kind.TALK, id, index, npc, step.lines(), line -> Quest.lineKey(id, step, line));
                    return;
                }
                if (step.type() == Quest.Type.DELIVER) {
                    if (progress.count() == 0 && !step.intro().isEmpty()) {
                        open(player, Kind.DELIVER, id, index, npc, step.intro(),
                                line -> Quest.introKey(id, step, line));
                    } else {
                        deliver(player, npc);
                    }
                    return;
                }
            }
        }
        if (npc.npcId().equals(StoryNpc.BULMA) && hasEarnedRadar(progress) && !carriesRadar(player)) {
            replaceRadar(player);
            return;
        }
        if (npc.npcId().equals(ROSHI) && Nimbus.earned(player)) {
            if (Abilities.grant(player, Abilities.KI_SENSE)) {
                say(player, ROSHI, "npc.dragonblocksuper.master_roshi.ki_sense");
                return;
            }
            if (Demonstration.isBusy(npc)) {
                return;
            }
            if (Demonstration.next(player, npc).isPresent()) {
                // He begins once they have stopped reading.
                open(player, Kind.SHOW, null, 0, npc, List.of(ROSHI), ignored -> "npc.dragonblocksuper.master_roshi.show");
                return;
            }
            if (!player.getInventory().contains(stack -> stack.is(ModItems.FLYING_NIMBUS))) {
                boolean given = player.getInventory().add(new ItemStack(ModItems.FLYING_NIMBUS.get()));
                say(player, ROSHI, "npc.dragonblocksuper.master_roshi." + (given ? "new_nimbus" : "no_room"));
                return;
            }
            if (!carriesShell(player)) {
                boolean given = player.getInventory().add(new ItemStack(ModItems.WEIGHTED_TURTLE_SHELL.get()));
                say(player, ROSHI, "npc.dragonblocksuper.master_roshi." + (given
                        ? Feats.has(player, TrainingWeights.FEAT) ? "new_shell" : "turtle_shell" : "no_room_shell"));
                return;
            }
            if (progress.completed().contains(FINALE)) {
                if (IslandMap.give(player)) {
                    say(player, ROSHI, "npc.dragonblocksuper.master_roshi.island_map");
                    return;
                }
            }
            long today = Challenges.day(player);
            if (Challenges.choresWait(player) && !Long.valueOf(today).equals(ASKED.put(player.getUUID(), today))) {
                say(player, ROSHI, "npc.dragonblocksuper.master_roshi.chores");
                return;
            }
            if (progress.completed().contains(FINALE)) {
                say(player, ROSHI, "npc.dragonblocksuper.master_roshi.later");
                return;
            }
        }
        if (npc.npcId().equals(StoryNpc.GOKU) && progress.completed().contains(FINALE)
                && !player.getInventory().contains(stack -> stack.is(ModItems.POWER_POLE))) {
            boolean given = player.getInventory().add(new ItemStack(ModItems.POWER_POLE.get()));
            say(player, StoryNpc.GOKU, "npc.dragonblocksuper.goku." + (given ? "power_pole" : "no_room"));
            return;
        }
        SmallTalk.next(player, npc, progress).ifPresent(key -> say(player, npc.npcId(), key));
    }

    private static boolean carriesShell(ServerPlayer player) {
        return player.getInventory().contains(stack -> stack.is(ModItems.WEIGHTED_TURTLE_SHELL))
                || Accessories.worn(player).stream().anyMatch(stack -> stack.is(ModItems.WEIGHTED_TURTLE_SHELL));
    }

    private static void open(ServerPlayer player, Kind kind, Identifier quest, int step, StoryNpc npc,
                             List<Identifier> speakers, IntFunction<String> key) {
        var lines = IntStream.range(0, speakers.size())
                .filter(i -> !speakers.get(i).equals(SAIYAN_ASIDE)
                        || PlayerDataHelper.get(player).getRace() == Race.SAIYAN)
                .mapToObj(i -> new DialoguePayload.Line(Quest.speakerKey(speakers.get(i)), key.apply(i))).toList();
        if (!lines.isEmpty()) {
            var dialogue = new Dialogue(++nextDialogue, kind, quest, step, npc);
            OPEN.put(player.getUUID(), dialogue);
            PacketDistributor.sendToPlayer(player, new DialoguePayload(dialogue.id(), lines));
        }
    }

    private static void say(ServerPlayer player, Identifier speaker, String key) {
        open(player, Kind.PLAIN, null, 0, null, List.of(speaker), ignored -> key);
    }

    /** The client closed or skipped a dialogue. Both count as having heard it. */
    public static void closeDialogue(ServerPlayer player, int id) {
        var dialogue = OPEN.get(player.getUUID());
        if (dialogue == null || dialogue.id() != id) {
            return;
        }
        OPEN.remove(player.getUUID());
        if (dialogue.kind() == Kind.PLAIN || !canPlay(player) || dialogue.npc().isRemoved()
                || dialogue.npc().level() != player.level() || player.distanceTo(dialogue.npc()) > TALK_RANGE) {
            return;
        }
        if (dialogue.kind() == Kind.SHOW) {
            Demonstration.start(player, dialogue.npc());
            return;
        }
        if (!progress(player).isOn(dialogue.quest(), dialogue.step())) {
            return;
        }
        if (dialogue.kind() == Kind.TALK) {
            finishStep(player, dialogue.quest(), dialogue.step(), false);
        } else {
            deliver(player, dialogue.npc());
        }
    }

    public static boolean isListening(ServerPlayer player) {
        return OPEN.containsKey(player.getUUID());
    }

    static void forgetDialogue(Player player) {
        OPEN.remove(player.getUUID());
    }

    private static void deliver(ServerPlayer player, StoryNpc npc) {
        var progress = progress(player);
        var quest = current(progress).orElse(null);
        if (quest == null) {
            return;
        }
        int index = progress.step();
        var step = quest.steps().get(index);
        if (step.type() != Quest.Type.DELIVER) {
            return;
        }
        int wanted = step.count() - progress.count();
        int taken = wanted <= 0 ? 0 : player.getInventory().clearOrCountMatchingItems(
                stack -> stack.is(step.item().orElseThrow()), wanted, player.inventoryMenu.getCraftSlots());
        if (taken > 0) {
            player.containerMenu.broadcastChanges();
            save(player, progress.withCount(progress.count() + taken));
            npc.playSound(SoundEvents.GENERIC_EAT.value(), 1.0F, 1.0F);
        }
        if (taken >= wanted) {
            finishStep(player, progress.quest().orElseThrow(), index, true);
        } else {
            player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.story.still_needs",
                    npc.getDisplayName(), wanted - taken));
        }
    }

    // Moving on

    /** @param speak whether the step's lines still have to be shown */
    private static void finishStep(ServerPlayer player, Identifier id, int index, boolean speak) {
        var progress = progress(player);
        var quest = current(progress).orElse(null);
        if (quest == null || !progress.isOn(id, index)) {
            return;
        }
        var step = quest.steps().get(index);
        boolean last = index == quest.steps().size() - 1;
        save(player, last ? startNext(progress.complete(id)) : progress.at(id, index + 1));
        give(player, step.rewards());
        shareStep(player, id, index, step);
        if (!last) {
            player.level().playSound(null, player.blockPosition(), ModSounds.STORY_QUEST_STEP.get(), SoundSource.PLAYERS,
                    0.5F, 1);
        }
        if (id.equals(MOUNTAIN) && step.name().equals("step3") && step.npc().filter(ROSHI::equals).isPresent()) {
            StorySites.bring(player, StorySites.MOUNTAIN);
        }
        if (id.equals(MARKED_STONE) && step.name().equals("step1")) {
            // Roshi's boat.
            StorySites.bring(player, StorySites.TRAINING_ISLAND);
        }
        if (id.equals(MOUNTAIN) && step.name().equals("step4")) {
            // They have just watched how it is done. Learning it takes until the end of the next chapter.
            Abilities.witness(player, Moves.KI_WAVE.id());
            // Under cover of the blast, to the place the mountain was.
            StorySites.bring(player, StorySites.RUINS);
            player.level().sendParticles(player, ParticleTypes.EXPLOSION_EMITTER, true, true,
                    player.getX(), player.getY() + 2, player.getZ() - 9, 3, 4, 1, 1, 0);
            player.level().playSound(null, player.blockPosition(), ModSounds.KI_EXPLOSION.get(),
                    SoundSource.PLAYERS, 1, 0.7F);
        }
        if (last) {
            give(player, quest.rewards());
            Feats.catchUp(player);
            if (Chapter.isFinale(id)) {
                PacketDistributor.sendToPlayer(player, ChapterResultsPayload.of(player, Chapter.of(id, progress)));
            }
            player.sendSystemMessage(Component.translatable("message.dragonblocksuper.story.complete",
                    Component.translatable(Quest.titleKey(id))));
            player.level().playSound(null, player.blockPosition(), ModSounds.STORY_QUEST_DONE.get(), SoundSource.PLAYERS,
                    0.7F, 1.0F);
            PlayerForms.checkProgressionUnlocks(player);
            if (id.equals(TURTLE_HERMIT)) {
                Demonstration.remind(player);
            }
        }
        NeoForge.EVENT_BUS.post(new QuestStepEvent(player, id, step.name(), last));
        if (speak) {
            open(player, Kind.PLAIN, id, index, null, step.lines(), line -> Quest.lineKey(id, step, line));
        }
    }

    /**
     * Friends who stand together and are on the same step finish it together. Fights already count for everyone who is
     * there. What is about one player alone, such as raising an attribute, stays theirs.
     */
    private static void shareStep(ServerPlayer player, Identifier id, int index, Quest.Step step) {
        boolean shared = switch (step.type()) {
            case REACH, TALK, DELIVER, TRIGGER -> true;
            // Picking something up. Getting to know someone is for each alone.
            case INTERACT -> step.npc().isEmpty();
            default -> false;
        };
        if (!shared || !ServerConfig.SHARE_QUESTS.get()) {
            return;
        }
        for (var mate : Parties.mates(player)) {
            var reading = OPEN.get(mate.getUUID());
            // Whoever is in the same conversation gets there by themselves.
            boolean listening = reading != null && reading.step() == index && id.equals(reading.quest());
            if (!listening && canPlay(mate) && mate.level() == player.level() && mate.distanceTo(player) < SHARE_RANGE
                    && progress(mate).isOn(id, index)) {
                finishStep(mate, id, index, true);
            }
        }
    }

    private static void give(ServerPlayer player, Quest.Rewards rewards) {
        if (rewards.trainingPoints() > 0) {
            int gained = AttributeProgressionService.awardTrainingPoints(player, rewards.trainingPoints());
            PlayerDataSync.sync(player);
            player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.training_points_gained", gained));
        }
        rewards.items().forEach(item -> giveItem(player, item));
        rewards.teaches().forEach(id -> Abilities.find(id).ifPresentOrElse(ability -> Abilities.teach(player, ability),
                () -> DragonBlockSuper.LOGGER.warn("A quest teaches {}, which does not exist", id)));
        rewards.forms().forEach(id -> PlayerForms.grant(player, id));
        rewards.grants().forEach(id -> Abilities.find(id).ifPresentOrElse(ability -> Abilities.grant(player, ability),
                () -> DragonBlockSuper.LOGGER.warn("A quest grants {}, which does not exist", id)));
    }

    private static void giveItem(ServerPlayer player, Item item) {
        var stack = new ItemStack(item);
        Component name = stack.getHoverName();
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
            player.sendSystemMessage(Component.translatable("message.dragonblocksuper.story.inventory_full", name));
        }
    }

    /** Called about once a second. */
    static void tick(ServerPlayer player, Set<Identifier> missingSites) {
        if (!canPlay(player)) {
            return;
        }
        refresh(player);
        Challenges.tick(player);
        var progress = progress(player);
        var quest = current(progress).orElse(null);
        if (progress.completed().contains(FINALE)
                && StorySites.position(player.level().getServer(), StorySites.YARD).isEmpty()) {
            // Worlds that finished the chapter when Goku still went back to the cell.
            missingSites.add(StorySites.YARD);
        }
        if (quest == null) {
            return;
        }
        Identifier id = progress.quest().orElseThrow();
        var server = player.level().getServer();
        missingSites.addAll(sitesOf(quest));
        // Look one quest ahead, so the way is known by the time it starts.
        var after = new ArrayList<>(progress.completed());
        after.add(id);
        Quests.next(after).flatMap(Quests::find).ifPresent(next -> missingSites.addAll(sitesOf(next)));
        missingSites.removeAll(StorySites.positions(server).keySet());

        // The next one is set up early, so that players walk up to it. Not during another, or both casts are there at once.
        int ahead = quest.steps().get(progress.step()).type() == Quest.Type.ENCOUNTER ? 1 : 2;
        for (int i = progress.step(); i < Math.min(progress.step() + ahead, quest.steps().size()); i++) {
            var step = quest.steps().get(i);
            if (step.type() == Quest.Type.ENCOUNTER) {
                Identifier site = step.site().orElseThrow();
                Identifier encounter = step.encounter().orElseThrow();
                StorySites.position(server, site)
                        .ifPresent(middle -> Encounters.prepare(player, encounter, site, middle));
            }
        }

        int index = progress.step();
        var step = quest.steps().get(index);
        if (id.equals(MOUNTAIN) && !progress.isPast(quest, "step4") && player.level().dimension() == Level.OVERWORLD) {
            StorySites.position(server, StorySites.MOUNTAIN).filter(pos -> player.distanceToSqr(pos.getCenter()) < 128 * 128)
                    .ifPresent(pos -> {
                        var peak = pos.offset(0, 27, -24).getCenter();
                        player.level().sendParticles(player, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, true,
                                peak.x, peak.y, peak.z, 20, 3, 2, 3, 0.03);
                        player.level().sendParticles(player, ParticleTypes.FLAME, true, true,
                                peak.x, peak.y - 4, peak.z, 80, 3, 2, 3, 0.02);
                    });
        }
        if (step.type() == Quest.Type.REACH && player.level().dimension() == Level.OVERWORLD) {
            StorySites.position(server, step.site().orElseThrow()).ifPresent(middle -> {
                double x = player.getX() - middle.getX() - 0.5;
                double z = player.getZ() - middle.getZ() - 0.5;
                if (x * x + z * z <= (double) step.radius() * step.radius()
                        && (step.radius() > 4 || Math.abs(player.getY() - middle.getY()) <= step.radius())) {
                    finishStep(player, id, index, true);
                }
            });
        } else if (step.type() == Quest.Type.UPGRADE && Arrays.stream(AttributeType.values()).allMatch(type ->
                type.get(PlayerDataHelper.get(player).getAttributes()) >= AttributeProgressionService.MAX_TRAINING_RANK)) {
            // Nothing left to raise.
            finishStep(player, id, index, true);
        } else if (step.type() == Quest.Type.ADVANCEMENT) {
            var advancement = server.getAdvancements().get(step.advancement().orElseThrow());
            if (advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone()) {
                finishStep(player, id, index, true);
            }
        }
    }

    private static Set<Identifier> sitesOf(Quest quest) {
        var sites = new HashSet<Identifier>();
        quest.steps().forEach(step -> step.site().ifPresent(sites::add));
        if (sites.contains(StorySites.VILLAGE)) {
            sites.add(StorySites.OOLONG_HOUSE);
        }
        return sites;
    }

    /** The player bought a rank of an attribute. */
    public static void attributeRaised(ServerPlayer player) {
        var progress = progress(player);
        current(progress).ifPresent(quest -> {
            if (quest.steps().get(progress.step()).type() == Quest.Type.UPGRADE) {
                finishStep(player, progress.quest().orElseThrow(), progress.step(), true);
            }
        });
    }

    /** For addons: something a {@link Quest.Type#TRIGGER} step counts has happened. Does nothing on any other step. */
    public static void trigger(ServerPlayer player, Identifier trigger) {
        trigger(player, trigger, 1);
    }

    public static void trigger(ServerPlayer player, Identifier trigger, int amount) {
        var progress = progress(player);
        var step = current(progress).map(quest -> quest.steps().get(progress.step())).orElse(null);
        if (!canPlay(player) || amount <= 0 || step == null || step.type() != Quest.Type.TRIGGER
                || step.trigger().filter(trigger::equals).isEmpty()) {
            return;
        }
        int count = (int) Math.min((long) progress.count() + amount, step.count());
        save(player, progress.withCount(count));
        if (count >= step.count()) {
            finishStep(player, progress.quest().orElseThrow(), progress.step(), true);
        }
    }

    // Encounters

    /** The step after the current one in the same quest. */
    public static Optional<Quest.Step> nextStep(ServerPlayer player) {
        var progress = progress(player);
        return current(progress).filter(quest -> progress.step() + 1 < quest.steps().size())
                .map(quest -> quest.steps().get(progress.step() + 1));
    }

    /** Whether a player may take part: it is their step in the story, or a fight they asked for. */
    public static boolean isOnEncounter(ServerPlayer player, Identifier encounter) {
        return isOnStoryEncounter(player, encounter) || canPlay(player) && Challenges.isOn(player, encounter);
    }

    static boolean isOnStoryEncounter(ServerPlayer player, Identifier encounter) {
        var progress = progress(player);
        return canPlay(player) && current(progress)
                .flatMap(quest -> quest.steps().get(progress.step()).encounter())
                .filter(encounter::equals).isPresent();
    }

    public static void sceneDialogue(ServerPlayer player, Identifier encounter) {
        if (isOnStoryEncounter(player, encounter)) {
            var progress = progress(player);
            Identifier id = progress.quest().orElseThrow();
            int index = progress.step();
            var step = current(progress).orElseThrow().steps().get(index);
            open(player, Kind.PLAIN, id, index, null, step.lines(), line -> Quest.lineKey(id, step, line));
        }
    }

    public static void encounterWon(ServerPlayer player, Identifier encounter) {
        encounterWon(player, encounter, true);
    }

    public static void encounterWon(ServerPlayer player, Identifier encounter, boolean speak) {
        if (isOnStoryEncounter(player, encounter)) {
            var progress = progress(player);
            finishStep(player, progress.quest().orElseThrow(), progress.step(), speak);
        }
    }

    public static void showEncounterCount(ServerPlayer player, Identifier encounter, int count) {
        var progress = progress(player);
        if (progress.count() != count && isOnStoryEncounter(player, encounter)) {
            save(player, progress.withCount(count));
        }
    }

    // The radar

    public static boolean carriesRadar(Player player) {
        return player.getInventory().contains(stack -> stack.is(ModItems.DRAGON_RADAR));
    }

    private static boolean hasEarnedRadar(StoryProgress progress) {
        return progress.completed().stream().map(Quests::find).flatMap(Optional::stream)
                .anyMatch(quest -> quest.rewards().items().contains(ModItems.DRAGON_RADAR.get()));
    }

    private static void replaceRadar(ServerPlayer player) {
        boolean given = player.getInventory().add(new ItemStack(ModItems.DRAGON_RADAR.get()));
        say(player, StoryNpc.BULMA, "npc.dragonblocksuper.bulma." + (given ? "new_radar" : "no_room"));
    }

    // For the operator command

    /** Puts a player at the start of a step, counted from 0. One past the end means finished. */
    public static void set(ServerPlayer player, Identifier id, int step) {
        forgetDialogue(player);
        var progress = new StoryProgress(Optional.empty(), 0, "", 0, Quests.before(id));
        boolean done = step >= Quests.find(id).orElseThrow().steps().size();
        save(player, done ? startNext(progress.complete(id)) : progress.at(id, step));
        PlayerForms.checkProgressionUnlocks(player);
    }

    public static void reset(ServerPlayer player) {
        forgetDialogue(player);
        save(player, StoryProgress.EMPTY);
        refresh(player);
    }
}
