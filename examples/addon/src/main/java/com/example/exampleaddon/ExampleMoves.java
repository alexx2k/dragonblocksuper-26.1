package com.example.exampleaddon;

import com.alex2k.dragonblocksuper.move.KiAttacks;
import com.alex2k.dragonblocksuper.move.Move;
import com.alex2k.dragonblocksuper.move.MoveReleaseEvent;
import com.alex2k.dragonblocksuper.move.MoveShapes;
import com.alex2k.dragonblocksuper.move.MoveStyle;
import com.alex2k.dragonblocksuper.move.Moves;
import net.neoforged.neoforge.common.NeoForge;

final class ExampleMoves {
    /** A new move: three bolts in a fan. The quest "A Favour for the Hermit" teaches it. */
    static final Move TRIPLE_BLAST = new Move(
            ExampleAddon.id("triple_blast"),
            MoveShapes.of(MoveStyle.BLAST, release -> {
                // The damage of a release is for the whole attack, so each bolt gets a third.
                var third = release.withDamage(release.damage() / 3);
                for (int turn = -8; turn <= 8; turn += 8) {
                    KiAttacks.blast(third, turn, 0);
                }
            }),
            14,      // Ki for a new fighter
            6.0F,    // damage. A Basic Ki Blast has 4
            30,      // cooldown in ticks
            10,      // ticks to charge, or 0 to fire at once
            0.2F,    // radius in blocks
            48,      // reach in blocks
            60,      // Training Points to learn it
            0);      // level that teaches it. 0 means something else does, here a quest

    private ExampleMoves() {
    }

    static void register() {
        Moves.register(TRIPLE_BLAST);

        // Changing what a move of the mod does: Energy Burst also heals a little. Its numbers are changed in
        // data/exampleaddon/move_edit instead, where server owners can adjust them.
        Moves.edit(Moves.ENERGY_BURST.id(), move -> {
            var before = move.shape();
            return move.withShape(MoveShapes.of(before.style(), release -> {
                before.release(release);
                release.player().heal(2);
            }));
        });

        // Reacting to every move: the last stand. Below a quarter of their health, a fighter hits 25% harder.
        NeoForge.EVENT_BUS.addListener((MoveReleaseEvent event) -> {
            var player = event.release().player();
            if (player.getHealth() < player.getMaxHealth() / 4) {
                event.setRelease(event.release().withDamage(event.release().damage() * 1.25F));
            }
        });
    }
}
