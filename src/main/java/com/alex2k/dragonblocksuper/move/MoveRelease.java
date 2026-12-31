package com.alex2k.dragonblocksuper.move;

import net.minecraft.server.level.ServerPlayer;

/**
 * One use of a move, with everything already worked out: stats, upgrades, power release, form boost and charge.
 *
 * @param charge how far it was charged, up to 1
 * @param damage in half hearts, for the whole attack
 * @param size   radius of the energy in blocks
 * @param reach  how far it goes in blocks
 */
public record MoveRelease(ServerPlayer player, Move move, float charge, float damage, float size, float reach,
                          int color, int core) {
    /** How much training a hit is worth, against 1 for a Basic Ki Blast. */
    public float trainingWeight() {
        return move.damage() / Moves.BASIC_KI_BLAST.damage() * charge;
    }
}
