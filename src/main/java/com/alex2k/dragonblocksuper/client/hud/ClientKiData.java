package com.alex2k.dragonblocksuper.client.hud;

public final class ClientKiData {

    private static int currentKi;
    private static int maxKi;

    private ClientKiData() {
    }

    public static int getCurrentKi() {
        return currentKi;
    }

    public static int getMaxKi() {
        return maxKi;
    }

    public static void set(int currentKi, int maxKi) {
        ClientKiData.currentKi = currentKi;
        ClientKiData.maxKi = maxKi;
    }
}