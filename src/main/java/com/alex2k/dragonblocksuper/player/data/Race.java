package com.alex2k.dragonblocksuper.player.data;

import com.mojang.serialization.Codec;

public enum Race {
    HUMAN,
    SAIYAN;

    public static final Codec<Race> CODEC = Codec.STRING.xmap(
            Race::valueOf,
            Race::name
    );
}