package com.alex2k.dragonblocksuper.player.state;

import com.alex2k.dragonblocksuper.move.MoveCasting;
import com.alex2k.dragonblocksuper.player.dodge.DodgeState;
import com.alex2k.dragonblocksuper.player.guard.GuardState;
import com.alex2k.dragonblocksuper.player.form.Transformations.Charge;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;

public class PlayerState {

    private boolean charging;
    private Charge transformationCharge;
    private int transformedTicks;
    private int releasePercent = PlayerStatCalculator.BASE_RELEASE_PERCENT;
    private long nextMeleeTrainingTick;
    private long nextReleaseAdjustmentTick;
    private long nextScanTick;

    /** Limits how often a scouter answers. */
    public boolean mayScan(long gameTime) {
        if (gameTime < nextScanTick) {
            return false;
        }
        nextScanTick = gameTime + 3;
        return true;
    }

    private final DodgeState dodge = new DodgeState();

    public DodgeState dodge() {
        return dodge;
    }

    private final MoveCasting.Active casting = new MoveCasting.Active();

    public MoveCasting.Active casting() {
        return casting;
    }

    private final GuardState guard = new GuardState();

    public GuardState guard() {
        return guard;
    }

    private int chargeTicks;
    private double recoveredKi;

    /** How long the player has been charging without a break. */
    public int chargeTicks() {
        return chargeTicks;
    }

    public void advanceCharge() {
        chargeTicks = charging ? chargeTicks + 1 : 0;
    }

    public void restartCharge() {
        chargeTicks = 0;
    }

    /** Adds to the Ki recovered so far and returns the whole points due. Adding nothing drops any remainder. */
    public int collectRecoveredKi(double amount) {
        recoveredKi = amount <= 0 ? 0 : recoveredKi + amount;
        int due = (int) recoveredKi;
        recoveredKi -= due;
        return due;
    }

    private boolean flightExhausted;
    private boolean flightSpeed;
    private float flightCost;

    public boolean isFlightExhausted() {
        return flightExhausted;
    }

    public void setFlightExhausted(boolean flightExhausted) {
        this.flightExhausted = flightExhausted;
    }

    /** Whether the player's flying speed is currently one this mod set. */
    public boolean hasFlightSpeed() {
        return flightSpeed;
    }

    public void setFlightSpeed(boolean flightSpeed) {
        this.flightSpeed = flightSpeed;
    }

    /** Adds to the Ki owed for flying and, when collecting, returns the whole points due. */
    public int addFlightCost(float cost, boolean collect) {
        flightCost += cost;
        if (!collect) {
            return 0;
        }
        int due = (int) flightCost;
        flightCost -= due;
        return due;
    }

    public int releasePercent() {
        return releasePercent;
    }

    public void setReleasePercent(int releasePercent) {
        this.releasePercent = releasePercent;
    }

    public boolean tryAdjustRelease(long tick) {
        if (tick < nextReleaseAdjustmentTick) {
            return false;
        }
        nextReleaseAdjustmentTick = tick + 10;
        return true;
    }

    public boolean tryMeleeTraining(long tick) {
        if (tick < nextMeleeTrainingTick) {
            return false;
        }
        nextMeleeTrainingTick = tick + 12;
        return true;
    }

    public PlayerState() {
        this.charging = false;
    }

    public boolean isCharging() {
        return charging;
    }

    public void setCharging(boolean charging) {
        this.charging = charging;
    }

    public Charge transformationCharge() {
        return transformationCharge;
    }

    public void setTransformationCharge(Charge charge) {
        transformationCharge = charge;
    }

    public void resetTransformedTicks() {
        transformedTicks = 0;
    }

    public int advanceTransformedTicks() {
        return ++transformedTicks;
    }
}
