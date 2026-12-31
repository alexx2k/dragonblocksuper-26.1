package com.alex2k.dragonblocksuper.player.data;

/**
 * Ready-made hair colours for the creator, which also mixes any other. The renderer derives all shading from the one RGB
 * value. Transformations use their own colour and ignore this.
 */
public enum HairColor {
    BLACK(0x282B35),
    BROWN(0x5A3A24),
    DARK_BLUE(0x26306B),
    RED(0x8C2B22),
    SILVER(0xC9CED9),
    PURPLE(0x5B3A7E),
    BLONDE(0xE0BC63),
    TEAL(0x2F9C96);

    private final int rgb;

    HairColor(int rgb) {
        this.rgb = rgb;
    }

    public int rgb() {
        return rgb;
    }
}
