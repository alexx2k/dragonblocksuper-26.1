package com.alex2k.dragonblocksuper.player.ability;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.move.MoveEditing;
import com.alex2k.dragonblocksuper.network.PlayerDataSync;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.move.Move;
import com.alex2k.dragonblocksuper.move.Moves;
import com.alex2k.dragonblocksuper.story.Story;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Every move and skill, and the server rules for them: seeing one, being taught it (by the story, or by seeing it at a
 * high enough level) and then learning it with Training Points.
 */
public final class Abilities {
    private static final Map<Identifier, Ability> ALL = new LinkedHashMap<>();
    private static final Map<Identifier, List<Consumer<ServerPlayer>>> TICKS = new LinkedHashMap<>();
    private static volatile Map<Identifier, Ability> current;
    private static final Identifier BASIC_KI_BLAST =
            Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "basic_ki_blast");

    private static final double SIGHT_RANGE = 32;
    /** Cosine of the angle from the middle of the view within which something counts as watched. */
    private static final double IN_VIEW = 0.5;

    // Costs are placeholders until balancing.
    public static final Ability FLIGHT = register("flight", Ability.Kind.SKILL, 150);
    public static final Ability DODGE = register("dodge", Ability.Kind.SKILL, 0);
    public static final Ability BLOCK = register("block", Ability.Kind.SKILL, 0);
    public static final Ability HEAVY_BLOW = register(new Ability(
            Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "heavy_blow"), Ability.Kind.SKILL, 120, 0));
    public static final Ability HIGH_JUMP = register("high_jump", Ability.Kind.SKILL, 100);
    /** Makes {@link #DODGE} leave an image behind. */
    public static final Ability AFTERIMAGE = register("afterimage", Ability.Kind.SKILL, 150);
    public static final Ability KI_SENSE = register(new Ability(
            Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "ki_sense"), Ability.Kind.SKILL, 80, 0));
    public static final Ability IMAGE_TRAINING = register(new Ability(
            Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "image_training"), Ability.Kind.SKILL, 60, 10));

    static {
        SkillLevels.register(KI_SENSE, 120, 180, 260, 360);
    }

    private Abilities() {
    }

    private static Ability register(String path, Ability.Kind kind, int cost) {
        return register(new Ability(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, path), kind, cost, 0));
    }

    /**
     * Register the same skill on both sides during common mod construction. Attacks go through {@code Moves.register}
     * instead, which also calls this.
     */
    public static synchronized Ability register(Ability ability) {
        if (ALL.putIfAbsent(ability.id(), ability) != null) {
            throw new IllegalArgumentException("Duplicate ability ID: " + ability.id());
        }
        refresh();
        return ability;
    }

    /** A skill that does something by itself: the action runs every server tick for each living player who learned it. */
    public static synchronized Ability register(Ability ability, Consumer<ServerPlayer> everyTick) {
        register(ability);
        onTick(ability.id(), everyTick);
        return ability;
    }

    /**
     * Adds something to a skill from this mod or another: the action runs every server tick for each living player who
     * learned it, after what the skill already does. Call it during common mod construction.
     */
    public static synchronized void onTick(Identifier skill, Consumer<ServerPlayer> everyTick) {
        TICKS.computeIfAbsent(skill, id -> new ArrayList<>()).add(everyTick);
    }

    /** Call on the server each tick. */
    public static void tick(ServerPlayer player) {
        if (!TICKS.isEmpty()) {
            var learned = book(player).learned();
            TICKS.forEach((id, actions) -> {
                if (learned.contains(id) && find(id).isPresent()) {
                    actions.forEach(action -> action.accept(player));
                }
            });
        }
    }

    /** As its mod registered it, before any edits. */
    public static synchronized Optional<Ability> registered(Identifier id) {
        return Optional.ofNullable(ALL.get(id));
    }

    /** Everything registered, including what an edit disabled. */
    public static synchronized List<Ability> registered() {
        return List.copyOf(ALL.values());
    }

    /** Works everything out again the next time it is needed. */
    public static synchronized void refresh() {
        current = null;
    }

    private static Map<Identifier, Ability> current() {
        var known = current;
        // Asked for first, so the two classes never wait for each other.
        return known == null ? workOut(Moves.all()) : known;
    }

    private static synchronized Map<Identifier, Ability> workOut(List<Move> moves) {
        var edits = AbilityEdits.current();
        var abilities = new LinkedHashMap<Identifier, Ability>();
        ALL.forEach((id, ability) -> {
            if (!edits.disabled().contains(id)) {
                abilities.put(id, ability);
            }
        });
        // Moves have their own edits, which also say what they cost to learn.
        moves.forEach(move -> abilities.computeIfPresent(move.id(), (id, before) ->
                new Ability(id, Ability.Kind.MOVE, move.learnCost(), move.unlockLevel())));
        edits.skills().forEach(skill -> abilities.computeIfPresent(skill.id(), (id, before) -> skill));
        current = abilities;
        return abilities;
    }

    public static List<Ability> all() {
        return List.copyOf(current().values());
    }

    /** A move or skill with every edit applied. Empty if its mod is gone or an edit disabled it. */
    public static Optional<Ability> find(Identifier id) {
        return Optional.ofNullable(current().get(id));
    }

    public static AbilityBook book(Player player) {
        return player.getExistingData(ModAttachments.ABILITIES).orElse(AbilityBook.EMPTY);
    }

    public static boolean has(Player player, Ability ability) {
        return hasLearned(player, ability.id());
    }

    public static boolean hasLearned(Player player, Identifier id) {
        return book(player).learned().contains(id) && find(id).isPresent();
    }

    /** New and returning characters start with the basics. Keep learned and addon entries intact. */
    public static void grantBasics(ServerPlayer player) {
        if (!player.getData(ModAttachments.CHARACTER_APPEARANCE).created()) {
            return;
        }
        var original = book(player);
        var updated = original.seen().isPresent() ? original : fromBeforeSeeing(player, original);
        for (Identifier basic : List.of(BLOCK.id(), DODGE.id(), BASIC_KI_BLAST)) {
            var ability = find(basic).orElse(null);
            if (ability != null) {
                updated = updated.teach(ability).learn(ability);
            }
        }
        if (updated != original) {
            player.setData(ModAttachments.ABILITIES, updated);
        }
        checkLevel(player);
        MoveEditing.grantLearned(player);
    }

    /**
     * Levels used to teach by themselves. What was only offered that way waits until the player sees it. What they
     * paid for, or were shown in the story, stays.
     */
    private static AbilityBook fromBeforeSeeing(ServerPlayer player, AbilityBook book) {
        var taught = book.taught().stream().filter(id -> book.learned().contains(id)
                || (id.equals(Moves.KI_WAVE.id()) ? Story.sawKiWave(player)
                : !id.equals(HEAVY_BLOW.id()) && find(id).filter(ability -> ability.unlockLevel() > 0).isEmpty())).toList();
        var seen = new ArrayList<>(taught);
        book.learned().stream().filter(id -> !seen.contains(id)).forEach(seen::add);
        return new AbilityBook(taught, book.learned(), Optional.of(List.copyOf(seen)));
    }

    /**
     * The player watched someone do this. From its level on they are taught it, now or when they get there. Something
     * without a level still needs a teacher.
     */
    public static void witness(ServerPlayer player, Identifier ability) {
        var book = book(player);
        if (!book.saw(ability) && find(ability).isPresent()
                && player.getData(ModAttachments.CHARACTER_APPEARANCE).created()) {
            player.setData(ModAttachments.ABILITIES, book.see(ability));
            checkLevel(player);
        }
    }

    /** Call when someone does this in the world. Everyone who is watching them has then seen it. */
    public static void show(LivingEntity doer, Identifier ability) {
        if (doer.level() instanceof ServerLevel level) {
            for (var player : level.players()) {
                if (player != doer && !book(player).saw(ability) && isWatching(player, doer)) {
                    witness(player, ability);
                }
            }
        }
    }

    public static boolean isWatching(ServerPlayer player, LivingEntity doer) {
        var way = doer.getEyePosition().subtract(player.getEyePosition());
        return player.level() == doer.level() && player.isAlive() && !player.isSpectator()
                && !player.hasEffect(MobEffects.BLINDNESS) && way.lengthSqr() < SIGHT_RANGE * SIGHT_RANGE
                && way.normalize().dot(player.getLookAngle()) > IN_VIEW && player.hasLineOfSight(doer);
    }

    /** What the player's level has reached, but nobody has shown them yet. */
    public static List<Ability> unseen(Player player) {
        int level = PlayerDataHelper.get(player).getLevel();
        var book = book(player);
        return all().stream().filter(ability -> ability.unlockLevel() > 0 && level >= ability.unlockLevel()
                && !book.knows(ability) && !book.saw(ability.id())).toList();
    }

    /** Teaches whatever the player has seen and their level has reached. */
    public static void checkLevel(ServerPlayer player) {
        if (!player.getData(ModAttachments.CHARACTER_APPEARANCE).created()) {
            return;
        }
        int level = PlayerDataHelper.get(player).getLevel();
        for (Ability ability : all()) {
            if (ability.unlockLevel() > 0 && level >= ability.unlockLevel() && book(player).saw(ability.id())) {
                teach(player, ability);
            }
        }
    }

    /** The hook for story events. Returns false if the player knows it already or an edit disabled it. */
    public static boolean teach(ServerPlayer player, Ability ability) {
        var book = book(player);
        if (book.knows(ability) || find(ability.id()).isEmpty()) {
            return false;
        }
        player.setData(ModAttachments.ABILITIES, book.teach(ability));
        player.sendSystemMessage(Component.translatable("message.dragonblocksuper.ability.taught",
                Component.translatable(ability.translationKey())));
        return true;
    }

    /** Gives a skill outright, at no cost. Returns false if the player has it already or an edit disabled it. */
    public static boolean grant(ServerPlayer player, Ability ability) {
        var book = book(player);
        if (book.has(ability) || find(ability.id()).isEmpty()) {
            return false;
        }
        player.setData(ModAttachments.ABILITIES, book.teach(ability).learn(ability));
        MoveEditing.grantLearned(player);
        player.sendSystemMessage(Component.translatable("message.dragonblocksuper.ability.learned",
                Component.translatable(ability.translationKey())));
        return true;
    }

    /** Returns false if there was nothing to forget. */
    public static boolean forget(ServerPlayer player, Ability ability) {
        var book = book(player);
        if (!book.knows(ability) && !book.has(ability)) {
            return false;
        }
        player.setData(ModAttachments.ABILITIES, book.forget(ability));
        SkillLevels.set(player, ability, 1);
        MoveEditing.forget(player, ability.id());
        return true;
    }

    /** Spends Training Points on something already taught. */
    public static void learn(ServerPlayer player, Ability ability) {
        var book = book(player);
        var data = PlayerDataHelper.get(player);
        if (!player.isAlive() || player.isSpectator() || !book.knows(ability) || book.has(ability)
                || data.getTrainingPoints() < ability.cost()) {
            return;
        }
        data.setTrainingPoints(data.getTrainingPoints() - ability.cost());
        player.setData(ModAttachments.ABILITIES, book.learn(ability));
        MoveEditing.grantLearned(player);
        PlayerDataSync.sync(player);
    }
}
