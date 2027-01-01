package com.alex2k.dragonblocksuper.move;

import net.minecraft.server.level.ServerPlayer;

/**
 * One use of a move, with everything already worked out: stats, upgrades, power release, form boost and charge.
 *
 * @param own    the player's own version of the move, with its levels and looks
 * @param charge how far it was charged, up to 1
 * @param damage in half hearts, for the whole attack
 * @param size   radius of the energy in blocks
 * @param reach  how far it goes in blocks
 */
public record MoveRelease(ServerPlayer player, Move move, PlayerMove own, float charge, float damage, float size, float reach,
                          int color, int core) {
    public MoveRelease withDamage(float damage) {
        return new MoveRelease(player, move, own, charge, damage, size, reach, color, core);
    }

    public MoveRelease withRange(float size, float reach) {
        return new MoveRelease(player, move, own, charge, damage, size, reach, color, core);
    }

    public MoveRelease withColors(int color, int core) {
        return new MoveRelease(player, move, own, charge, damage, size, reach, color, core);
    }

    public MoveTrim trim() {
        return own.trim();
    }
}
