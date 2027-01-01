package com.alex2k.dragonblocksuper.move;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.ability.Ability;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.Identifier;

/** Every kind of attack. Each one is also an {@link Ability}, which is how players are taught and learn it. */
public final class Moves {
    private static final Map<Identifier, Move> ALL = new LinkedHashMap<>();

    // Charging has to beat throwing blasts for the same time, or nobody would. Costs follow damage, with a little off for
    // the risk of standing still.
    public static final Move BASIC_KI_BLAST = register(new Move(id("basic_ki_blast"), MoveShapes.BLAST,
            8, 4.0F, 12, 0, 0.2F, 60, 0, 0));
    public static final Move ENERGY_BURST = register(new Move(id("energy_burst"), MoveShapes.BURST,
            24, 10.0F, 80, 16, 5.0F, 5, 90, 10));
    public static final Move KI_WAVE = register(new Move(id("ki_wave"), MoveShapes.WAVE,
            36, 20.0F, 80, 24, 0.5F, 32, 120, 14));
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
        return move;
    }

    public static synchronized Optional<Move> find(Identifier id) {
        return Optional.ofNullable(ALL.get(id));
    }

    public static synchronized List<Move> all() {
        return List.copyOf(ALL.values());
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, path);
    }
}
