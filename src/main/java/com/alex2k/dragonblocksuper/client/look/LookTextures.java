package com.alex2k.dragonblocksuper.client.look;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.data.CharacterParts;
import com.alex2k.dragonblocksuper.player.data.Look;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

/**
 * Builds a skin for a {@link Look} by laying the body, clothes and face over each other in the chosen colours. The
 * pictures come from {@code tools/hair/build_looks.py}: a pure red, green or blue pixel takes one of three colours, with
 * 200 as the plain shade. Everything else is copied.
 */
public final class LookTextures {
    /** Twice the size of a Minecraft skin, in the same layout. */
    public static final int SIZE = 128;
    private static final int PLAIN_SHADE = 200;
    private static final int FACE = 16;
    private static final int KEEP = 48;
    private static final long UNUSED_MILLIS = 3000;

    private static final Map<Identifier, NativeImage> LAYERS = new HashMap<>();
    private static final Map<Key, Skin> SKINS = new LinkedHashMap<>(64, 0.75F, true);
    private static int created;

    private LookTextures() {
    }

    /** Two looks with the same key share one texture. */
    private record Key(Look look, int brows, int eyes, boolean slim) {
    }

    private static final class Skin {
        private final Identifier id;
        private long lastUsed;

        private Skin(Identifier id) {
            this.id = id;
        }
    }

    /** @param brows RGB of the eyebrows, normally the hair's */
    public static Identifier get(Look look, int brows, int eyes, boolean slim) {
        long now = Util.getMillis();
        var skin = SKINS.computeIfAbsent(new Key(look, brows, eyes, slim), LookTextures::create);
        skin.lastUsed = now;
        if (SKINS.size() > KEEP) {
            // Sliding through colours makes many. The oldest come first. Never drop one that may still be on screen.
            var oldest = SKINS.values().iterator();
            while (SKINS.size() > KEEP && oldest.hasNext()) {
                var next = oldest.next();
                if (now - next.lastUsed < UNUSED_MILLIS) {
                    break;
                }
                Minecraft.getInstance().getTextureManager().release(next.id);
                oldest.remove();
            }
        }
        return skin.id;
    }

    /** Resource packs may have changed the pictures. */
    static void reload() {
        LAYERS.values().forEach(NativeImage::close);
        LAYERS.clear();
        SKINS.values().forEach(skin -> Minecraft.getInstance().getTextureManager().release(skin.id));
        SKINS.clear();
    }

    private static Skin create(Key key) {
        var look = key.look();
        String arms = key.slim() ? "_slim" : "";
        var image = new NativeImage(SIZE, SIZE, true);
        draw(image, id("skin" + arms), 0, 0, look.skin(), look.skin(), look.skin());
        draw(image, outfit(look.outfit(), arms), 0, 0, look.mainColor(), look.trimColor(), look.skin());
        // The front of the head.
        draw(image, id("mouth/" + look.mouth()), FACE, FACE, look.skin(), look.skin(), look.skin());
        draw(image, id("eyes/" + look.eyes()), FACE, FACE, key.eyes(), key.brows(), look.skin());
        var id = Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "look/" + created++);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, image));
        return new Skin(id);
    }

    private static Identifier id(String layer) {
        return Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, layer);
    }

    /** Clothes from an addon that is gone turn into the usual ones. A missing slim picture uses the wide one. */
    private static Identifier outfit(String outfit, String arms) {
        var id = CharacterParts.id(CharacterParts.isOutfit(outfit) ? outfit : Look.NEW_CHARACTER.outfit())
                .withPrefix("outfit/");
        var slim = id.withSuffix(arms);
        return Minecraft.getInstance().getResourceManager().getResource(file(slim)).isPresent() ? slim : id;
    }

    private static Identifier file(Identifier layer) {
        return layer.withPath(path -> "textures/entity/player/look/" + path + ".png");
    }

    private static void draw(NativeImage target, Identifier layer, int x, int y, int red, int green, int blue) {
        var source = LAYERS.computeIfAbsent(layer, LookTextures::load);
        for (int row = 0; row < Math.min(source.getHeight(), SIZE - y); row++) {
            for (int column = 0; column < Math.min(source.getWidth(), SIZE - x); column++) {
                int pixel = source.getPixel(column, row);
                if (pixel >>> 24 != 0) {
                    target.setPixel(x + column, y + row, tint(pixel, red, green, blue));
                }
            }
        }
    }

    private static int tint(int pixel, int red, int green, int blue) {
        int r = pixel >> 16 & 255;
        int g = pixel >> 8 & 255;
        int b = pixel & 255;
        if (r > 0 && g == 0 && b == 0) {
            return shade(red, r);
        } else if (g > 0 && r == 0 && b == 0) {
            return shade(green, g);
        } else if (b > 0 && r == 0 && g == 0) {
            return shade(blue, b);
        }
        return pixel | 0xFF000000;
    }

    private static int shade(int rgb, int amount) {
        int out = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            out |= Math.min(255, (rgb >> shift & 255) * amount / PLAIN_SHADE) << shift;
        }
        return out;
    }

    private static NativeImage load(Identifier layer) {
        var path = file(layer);
        try (var input = Minecraft.getInstance().getResourceManager().open(path)) {
            var image = NativeImage.read(input);
            return image.getWidth() == SIZE / 2 && layer.getPath().startsWith("outfit/") ? doubled(image) : image;
        } catch (IOException exception) {
            DragonBlockSuper.LOGGER.warn("Couldn't read the character picture {}", path, exception);
            return new NativeImage(1, 1, true);
        }
    }

    /** Clothes drawn at the size of a normal Minecraft skin. */
    private static NativeImage doubled(NativeImage small) {
        try (small) {
            var image = new NativeImage(small.getWidth() * 2, small.getHeight() * 2, true);
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    image.setPixel(x, y, small.getPixel(x / 2, y / 2));
                }
            }
            return image;
        }
    }
}
