package com.alex2k.dragonblocksuper.player.state;

public class PlayerState {

    private boolean charging;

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
