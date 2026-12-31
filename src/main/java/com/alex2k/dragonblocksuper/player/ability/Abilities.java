package com.alex2k.dragonblocksuper.player.ability;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.move.MoveEditing;
import com.alex2k.dragonblocksuper.network.PlayerDataSync;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Every move and skill, and the server rules for them: teaching (by the story, or an operator for now) and then
 * learning with Training Points.
 */
public final class Abilities {
    private static final Map<Identifier, Ability> ALL = new LinkedHashMap<>();
    private static final Map<Identifier, Consumer<ServerPlayer>> TICKS = new LinkedHashMap<>();
    private static final Identifier BASIC_KI_BLAST =
            Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "basic_ki_blast");

    // Costs are placeholders until balancing.
    public static final Ability FLIGHT = register("flight", Ability.Kind.SKILL, 150);
    public static final Ability DODGE = register("dodge", Ability.Kind.SKILL, 0);
    public static final Ability BLOCK = register("block", Ability.Kind.SKILL, 0);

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
        return ability;
    }

    /** A skill that does something by itself: the action runs every server tick for each living player who learned it. */
    public static synchronized Ability register(Ability ability, Consumer<ServerPlayer> everyTick) {
        register(ability);
        TICKS.put(ability.id(), everyTick);
        return ability;
    }

    /** Call on the server each tick. */
    public static void tick(ServerPlayer player) {
        if (!TICKS.isEmpty()) {
            var learned = book(player).learned();
            TICKS.forEach((id, action) -> {
                if (learned.contains(id)) {
                    action.accept(player);
                }
            });
        }
    }

    public static synchronized List<Ability> all() {
        return List.copyOf(ALL.values());
    }

    public static synchronized Optional<Ability> find(Identifier id) {
        return Optional.ofNullable(ALL.get(id));
    }

    public static AbilityBook book(Player player) {
        return player.getExistingData(ModAttachments.ABILITIES).orElse(AbilityBook.EMPTY);
    }

    public static boolean has(Player player, Ability ability) {
        return book(player).has(ability);
    }

    public static boolean hasLearned(Player player, Identifier id) {
        return book(player).learned().contains(id);
    }

    /** New and returning characters start with the basics. Keep learned and addon entries intact. */
    public static void grantBasics(ServerPlayer player) {
        if (!player.getData(ModAttachments.CHARACTER_APPEARANCE).created()) {
            return;
        }
        var original = book(player);
        var updated = original;
        for (Ability basic : List.of(BLOCK, DODGE, find(BASIC_KI_BLAST).orElseThrow())) {
            updated = updated.teach(basic).learn(basic);
        }
        if (updated != original) {
            player.setData(ModAttachments.ABILITIES, updated);
        }
        checkLevel(player);
        MoveEditing.grantLearned(player);
    }

    /** Teaches whatever the player's level has reached. */
    public static void checkLevel(ServerPlayer player) {
        if (!player.getData(ModAttachments.CHARACTER_APPEARANCE).created()) {
            return;
        }
        int level = PlayerDataHelper.get(player).getLevel();
        for (Ability ability : all()) {
            if (ability.unlockLevel() > 0 && level >= ability.unlockLevel()) {
                teach(player, ability);
            }
        }
    }

    /** The hook for story events. Returns false if the player had already been taught it. */
    public static boolean teach(ServerPlayer player, Ability ability) {
        var book = book(player);
        if (book.knows(ability)) {
            return false;
        }
        player.setData(ModAttachments.ABILITIES, book.teach(ability));
        player.sendSystemMessage(Component.translatable("message.dragonblocksuper.ability.taught",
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
