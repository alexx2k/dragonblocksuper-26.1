package com.alex2k.dragonblocksuper.move;

import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;

/** What a player's version of a move can do, for one level of Willpower and power release. Used by server and menus. */
public record MoveStats(float damage, int kiCost, int chargeTicks, int cooldownTicks, float size, float reach) {
    /** Letting go sooner than this much of a charge fizzles out, and costs nothing. */
    public static final float LEAST_CHARGE = 0.35F;

    private static final float POWER_STEP = 0.08F;
    private static final float SIZE_STEP = 0.06F;
    private static final float REACH_STEP = 0.04F;

    /** @param release power release from 0 to 1 */
    public static MoveStats of(Move move, PlayerMove own, int willpower, float release) {
        // Every move grows with Willpower the way a Basic Ki Blast does, so none falls behind.
        float blast = Moves.BASIC_KI_BLAST.damage();
        float damage = PlayerStatCalculator.getKiDamage(blast, willpower, release) * move.damage() / blast
                * (1 + POWER_STEP * own.power());
        float listed = move.kiCost() * (1 + 0.05F * own.power() + 0.02F * own.size()) * (1 - 0.035F * own.focus());
        int cost = move.kiCost() == 0 ? 0
                : PlayerStatCalculator.getKiAttackCost(Math.max(1, Math.round(listed)), blast, willpower, release);
        return new MoveStats(damage, cost,
                Math.round(move.chargeTicks() * (1 - 0.04F * own.focus())),
                Math.round(move.cooldownTicks() * (1 - 0.03F * own.focus())),
                move.size() * (1 + SIZE_STEP * own.size()),
                move.reach() * (1 + REACH_STEP * own.size()));
    }

    /** A half charged move hits for less and costs less by the same share. */
    public static float chargeScale(float charge) {
        return 0.4F + 0.6F * Math.clamp(charge, 0.0F, 1.0F);
    }
}
