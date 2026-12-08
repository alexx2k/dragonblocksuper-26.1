package com.alex2k.dragonblocksuper.player.state;

import com.alex2k.dragonblocksuper.player.form.Transformations.Charge;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;

public class PlayerState {

    private boolean charging;
    private Charge transformationCharge;
    private int transformedTicks;
    private int releasePercent = PlayerStatCalculator.BASE_RELEASE_PERCENT;
    private long nextMeleeTrainingTick;
    private long nextReleaseAdjustmentTick;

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
        this.nextTechniqueUseTick = 0;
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


    private long nextTechniqueUseTick;

    public boolean canUseTechnique(long currentTick) {
        return currentTick >= nextTechniqueUseTick;
    }

    public void startTechniqueCooldown(
            long currentTick,
            int cooldownTicks
    ) {
        nextTechniqueUseTick = currentTick + cooldownTicks;
    }


}
