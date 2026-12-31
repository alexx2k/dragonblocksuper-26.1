package com.alex2k.dragonblocksuper.client.renderer;

import org.joml.Vector3f;

/**
 * Cel-style shading for hair meshes, worked out from a single colour: deeper roots, brighter tips, and a darker
 * tone on faces turned away from two fixed key lights. Positions are in blocks with the head's neck at the origin.
 */
final class HairShading {
    private static final Vector3f HEAD_CENTER = new Vector3f(0.0F, -0.25F, 0.0F);
    // Mirrored front and back, so the style reads as well from behind as from the front.
    private static final Vector3f FRONT_LIGHT = new Vector3f(-0.35F, -0.65F, -0.67F).normalize();
    private static final Vector3f BACK_LIGHT = new Vector3f(0.35F, -0.65F, 0.67F).normalize();

    private HairShading() {
    }

    /** ARGB for one corner of a face. */
    static int color(int rgb, Vector3f vertex, Vector3f normal) {
        boolean dark = brightness(rgb) < 0.4F;
        // Shadows lean warm on light hair; highlights on dark hair lean cool.
        int shadow = scale(rgb, 0.86F, dark ? 0.74F : 0.72F, dark ? 0.76F : 0.45F);
        int highlight = dark ? mix(rgb, 0x6F7FB5, 0.45F) : mix(rgb, 0xFFF6B8, 0.65F);
        float reach = Math.clamp((vertex.distance(HEAD_CENTER) - 0.3F) / 0.6F, 0.0F, 1.0F);
        int tone = reach < 0.45F ? mix(shadow, rgb, 0.35F + reach / 0.45F * 0.65F)
                : mix(rgb, highlight, (reach - 0.45F) / 0.55F);
        // Three flat steps keep neighbouring locks apart.
        float lit = Math.max(normal.dot(FRONT_LIGHT), normal.dot(BACK_LIGHT));
        if (lit < 0.2F) {
            tone = mix(tone, shadow, 0.85F);
        } else if (lit < 0.55F) {
            tone = mix(tone, shadow, 0.4F);
        }
        return 0xFF000000 | tone;
    }

    private static float brightness(int rgb) {
        return (0.3F * (rgb >> 16 & 255) + 0.59F * (rgb >> 8 & 255) + 0.11F * (rgb & 255)) / 255.0F;
    }

    private static int scale(int rgb, float r, float g, float b) {
        return (int) ((rgb >> 16 & 255) * r) << 16 | (int) ((rgb >> 8 & 255) * g) << 8 | (int) ((rgb & 255) * b);
    }

    private static int mix(int from, int to, float amount) {
        int out = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = from >> shift & 255;
            out |= (a + Math.round(((to >> shift & 255) - a) * amount)) << shift;
        }
        return out;
    }
}
