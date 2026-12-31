package com.alex2k.dragonblocksuper.player.data;

/**
 * Natural hair colours a character can have. The renderer derives all shading from the one RGB value, so adding a
 * choice here is enough. Transformations use their own colour and ignore this.
 */
public enum HairColor {
    BLACK(0x282B35),
    BROWN(0x5A3A24),
    DARK_BLUE(0x26306B),
    RED(0x8C2B22),
    SILVER(0xC9CED9),
    PURPLE(0x5B3A7E);

    private final int rgb;

    HairColor(int rgb) {
        this.rgb = rgb;
    }

    public int rgb() {
        return rgb;
    }

    public static boolean isSelectable(int rgb) {
        for (HairColor color : values()) {
            if (color.rgb == rgb) {
                return true;
            }
        }
        return false;
    }
}
