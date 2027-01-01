package com.alex2k.dragonblocksuper.player.state;

import com.alex2k.dragonblocksuper.move.MoveCasting;
import com.alex2k.dragonblocksuper.player.dodge.DodgeState;
import com.alex2k.dragonblocksuper.player.form.Awakening;
import com.alex2k.dragonblocksuper.player.form.Transformations.Charge;
import com.alex2k.dragonblocksuper.player.guard.GuardState;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;

public class PlayerState {
    /** Ticks without training after which a new fight starts counting from nothing. */
    private static final int TRAINING_PAUSE = 60;

    private boolean charging;
    private Charge transformationCharge;
    private int transformedTicks;
    private double formKi;
    private double formTraining;
    private long lastBlow = -1000;
    private int releasePercent = PlayerStatCalculator.BASE_RELEASE_PERCENT;
    private boolean heldBack;
    private double unpaidTraining;
    private int recentTraining;
    private long trainedAt;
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

    /** The player chose this. Below their limit they are holding back, and stay there until they raise it again. */
    public void chooseRelease(int percent, int limit) {
        releasePercent = percent;
        heldBack = percent < limit;
    }

    /** Power release follows its limit, unless the player is holding back. */
    public void limitRelease(int limit) {
        releasePercent = heldBack ? Math.min(releasePercent, limit) : limit;
    }

    public boolean tryAdjustRelease(long tick) {
        if (tick < nextReleaseAdjustmentTick) {
            return false;
        }
        nextReleaseAdjustmentTick = tick + 10;
        return true;
    }

    /** Small hits add up instead of being rounded away. */
    public int collectTraining(double points) {
        unpaidTraining += points;
        int whole = (int) unpaidTraining;
        unpaidTraining -= whole;
        return whole;
    }

    /** What the current fight has earned so far, as one number that grows reads better than many small ones. */
    public int recentTraining(int gained, long tick) {
        recentTraining = tick - trainedAt > TRAINING_PAUSE ? gained : recentTraining + gained;
        trainedAt = tick;
        return recentTraining;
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

    private Awakening.Running awakening;

    /** The scene of a first transformation, or null. */
    public Awakening.Running awakening() {
        return awakening;
    }

    public void setAwakening(Awakening.Running awakening) {
        this.awakening = awakening;
    }

    /** Collects training in a form and returns the whole seconds due. */
    public int collectFormTraining(double seconds) {
        formTraining += seconds;
        int whole = (int) formTraining;
        formTraining -= whole;
        return whole;
    }

    /** The game time of the last blow given to or taken from a hostile mob. */
    public long lastBlow() {
        return lastBlow;
    }

    public void setLastBlow(long tick) {
        lastBlow = tick;
    }

    /** Collects the Ki a form costs, as it may be less than one point a second. Returns the whole points due. */
    public int collectFormKi(double amount) {
        formKi += amount;
        int whole = (int) formKi;
        formKi -= whole;
        return whole;
    }

    public void resetTransformedTicks() {
        formKi = 0;
        transformedTicks = 0;
    }

    public int advanceTransformedTicks() {
        return ++transformedTicks;
    }
}
