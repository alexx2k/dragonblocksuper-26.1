package com.alex2k.dragonblocksuper.player.resource;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public class PlayerResources {

    private int currentKi;

    public static final MapCodec<PlayerResources> CODEC =
            RecordCodecBuilder.mapCodec(instance ->
                    instance.group(
                            Codec.INT.fieldOf("currentKi").forGetter(PlayerResources::getCurrentKi)
                    ).apply(instance, PlayerResources::new)
            );

    public PlayerResources() {
        this.currentKi = 0;
    }

    public PlayerResources(int currentKi) {
        this.currentKi = currentKi;
    }

    public int getCurrentKi() {
        return currentKi;
    }

    public void setCurrentKi(int currentKi) {
        this.currentKi = currentKi;
    }

    public void copyFrom(PlayerResources other) {
        // copy their current Ki into this object
        this.currentKi = other.currentKi;
    }

}