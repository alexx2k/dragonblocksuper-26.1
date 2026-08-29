package com.alex2k.dragonblocksuper.player.state;

public class PlayerState {

    private boolean charging;

    public PlayerState() {
        this.charging = false;
    }

    public boolean isCharging() {
        return charging;
    }

    public void setCharging(boolean charging) {
        this.charging = charging;
    }


}
