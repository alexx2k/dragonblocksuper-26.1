package com.alex2k.dragonblocksuper.move;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.ability.Ability;
import com.alex2k.dragonblocksuper.player.ability.AbilityEdits;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;
import net.minecraft.resources.Identifier;

/** Every kind of attack. Each one is also an {@link Ability}, which is how players are taught and learn it. */
public final class Moves {
    private static final Map<Identifier, Move> ALL = new LinkedHashMap<>();
    private static final Map<Identifier, List<UnaryOperator<Move>>> EDITS = new HashMap<>();
    private static volatile Map<Identifier, Move> current;

    // Charging has to beat throwing blasts for the same time, or nobody would. Costs follow damage, with a little off for
    // the risk of standing still.
    public static final Move BASIC_KI_BLAST = register(new Move(id("basic_ki_blast"), MoveShapes.BLAST,
            8, 4.0F, 12, 0, 0.2F, 60, 0, 0));
    public static final Move ENERGY_BURST = register(new Move(id("energy_burst"), MoveShapes.BURST,
            24, 10.0F, 80, 16, 5.0F, 5, 90, 10));
    // Taught by the story, at the end of Chapter 2. So no level of its own.
    public static final Move KI_WAVE = register(new Move(id("ki_wave"), MoveShapes.WAVE,
            36, 20.0F, 80, 24, 0.5F, 32, 120, 0));
    public static final Move KI_BOMB = register(new Move(id("ki_bomb"), MoveShapes.BOMB,
            52, 28.0F, 140, 50, 1.0F, 56, 180, 20));

    public static final Move KI_BARRAGE = register(new Move(id("ki_barrage"), MoveShapes.BARRAGE,
            32, 18.0F, 90, 10, 0.17F, 44, 110, 12));
    public static final Move SOLAR_FLARE = register(new Move(id("solar_flare"), MoveShapes.FLASH,
            20, 0, 240, 12, 1.0F, 14, 80, 8));
    public static final Move KI_DISC = register(new Move(id("ki_disc"), MoveShapes.DISC,
            34, 17.0F, 110, 26, 0.7F, 44, 150, 17));

    private Moves() {
    }

    /** Register the same move on both sides during common mod construction. */
    public static synchronized Move register(Move move) {
        if (ALL.containsKey(move.id())) {
            throw new IllegalArgumentException("Duplicate move ID: " + move.id());
        }
        Abilities.register(new Ability(move.id(), Ability.Kind.MOVE, move.learnCost(), move.unlockLevel()));
        ALL.put(move.id(), move);
        refresh();
        return move;
    }

    /**
     * Changes a move from this mod or another, such as what it does when it is let go. Call it on both sides during
     * common mod construction. It does not matter which mod loads first. To change only numbers, a file in
     * {@code move_edit} is simpler, and it has the last word.
     */
    public static synchronized void edit(Identifier id, UnaryOperator<Move> change) {
        EDITS.computeIfAbsent(id, ignored -> new ArrayList<>()).add(change);
        refresh();
        Abilities.refresh();
    }

    /** A move as its mod and {@link #edit} made it, before any edit files. */
    public static synchronized Optional<Move> registered(Identifier id) {
        Move move = ALL.get(id);
        for (var change : move == null ? List.<UnaryOperator<Move>>of() : EDITS.getOrDefault(id, List.of())) {
            move = change.apply(move);
            if (!move.id().equals(id)) {
                throw new IllegalArgumentException("An edit cannot change the ID of " + id);
            }
        }
        return Optional.ofNullable(move);
    }

    /** Works everything out again the next time it is needed. */
    public static synchronized void refresh() {
        current = null;
    }

    private static Map<Identifier, Move> current() {
        var known = current;
        return known == null ? workOut() : known;
    }

    private static synchronized Map<Identifier, Move> workOut() {
        var edits = AbilityEdits.current();
        var moves = new LinkedHashMap<Identifier, Move>();
        for (Identifier id : ALL.keySet()) {
            if (!edits.disabled().contains(id)) {
                moves.put(id, registered(id).orElseThrow());
            }
        }
        for (var numbers : edits.moves()) {
            moves.computeIfPresent(numbers.id(), (id, move) -> numbers.on(move));
        }
        current = moves;
        return moves;
    }

    /** A move with every edit applied. Empty if its mod is gone or an edit disabled it. */
    public static Optional<Move> find(Identifier id) {
        return Optional.ofNullable(current().get(id));
    }

    public static List<Move> all() {
        return List.copyOf(current().values());
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, path);
    }
}
