package com.alex2k.dragonblocksuper.player.state;

import com.alex2k.dragonblocksuper.player.form.Transformations.Charge;

public class PlayerState {

    private boolean charging;
    private Charge transformationCharge;
    private int transformedTicks;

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
