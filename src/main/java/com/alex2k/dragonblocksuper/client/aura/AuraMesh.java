package com.alex2k.dragonblocksuper.client.aura;

/**
 * Builds the flame silhouette in a flat plane: x to the viewer's right, y up from the feet. There is no drawn rim or
 * inner ring. Colour fades in from a clear middle and the outline is made only of the flames. Everything is generated,
 * so no aura textures are needed.
 */
public final class AuraMesh {
    /** Receives the quads, four vertices at a time. */
    public interface Sink {
        void vertex(float x, float y, float depth, int argb);
    }

    private final Sink sink;
    // How far behind the front layer, for stacking the flame layers in the world.
    private float depth;

    AuraMesh(Sink sink) {
        this.sink = sink;
    }

    void draw(AuraShape shape, int color, float strength, float time, int seed) {
        float alpha = shape.alpha() * strength;
        // Back to front: wide deep-coloured flames, the main body, then short pale flames.
        depth = 0.10F;
        flames(shape, 1.16F, shade(color, 0.92F), alpha * 0.45F, time * 0.83F, seed + 7, false);
        depth = 0.05F;
        flames(shape, 1.0F, color, alpha, time, seed, true);
        depth = 0.0F;
        flames(shape, 0.80F, lighten(color, 0.55F), alpha * 0.45F, time * 1.21F, seed + 13, false);
        streaks(shape, lighten(color, 0.25F), strength, time, seed + 29);
    }

    private void flames(AuraShape shape, float scale, int color, float alpha, float time, int seed, boolean body) {
        int pale = lighten(color, 0.65F);
        float travel = time * shape.flow();
        int step = (int) Math.floor(travel);
        float phase = travel - step;
        float centerY = shape.height() * 0.38F;
        for (int side = -1; side <= 1; side += 2) {
            // One extra segment so the flame entering at the feet slides in smoothly.
            for (int i = -1; i < shape.tongues(); i++) {
                float from = Math.clamp((i + phase) / shape.tongues(), 0.0F, 1.0F);
                float to = Math.clamp((i + 1 + phase) / shape.tongues(), 0.0F, 1.0F);
                if (to <= from) {
                    continue;
                }
                // Each flame and each valley keeps its random shape while it travels upward.
                int id = seed * 31 + (i - step) * 2 + (side + 1) / 2;
                float random = hash(id);
                float notchA = 1.0F - shape.ragged() * hash(id * 7 + 3);
                float notchB = 1.0F - shape.ragged() * hash((id + 2) * 7 + 3);
                float ax = side * outlineX(shape, from) * scale * notchA;
                float ay = lift(outlineY(shape, from) * scale, centerY, notchA);
                float bx = side * outlineX(shape, to) * scale * notchB;
                float by = lift(outlineY(shape, to) * scale, centerY, notchB);

                // Fade in from the ground so the base never reads as a solid curved edge.
                float alphaA = alpha * rise(from);
                float alphaB = alpha * rise(to);
                if (body) {
                    // Clear around the fighter, a faint pale wash, then full colour at the flame roots.
                    float iax = ax * 0.34F;
                    float iay = centerY + (ay - centerY) * 0.34F;
                    float ibx = bx * 0.34F;
                    float iby = centerY + (by - centerY) * 0.34F;
                    float max = ax * 0.72F;
                    float may = centerY + (ay - centerY) * 0.72F;
                    float mbx = bx * 0.72F;
                    float mby = centerY + (by - centerY) * 0.72F;
                    quad(iax, iay, pale, 0, max, may, pale, alpha * 0.22F, mbx, mby, pale, alpha * 0.22F,
                            ibx, iby, pale, 0);
                    quad(max, may, pale, alpha * 0.22F, ax, ay, color, alphaA, bx, by, color, alphaB,
                            mbx, mby, pale, alpha * 0.22F);
                } else {
                    float iax = ax * 0.68F;
                    float iay = centerY + (ay - centerY) * 0.68F;
                    float ibx = bx * 0.68F;
                    float iby = centerY + (by - centerY) * 0.68F;
                    quad(iax, iay, color, 0, ax, ay, color, alphaA, bx, by, color, alphaB, ibx, iby, color, 0);
                }

                // The flame: mostly upward, leaning out near the feet. A few are much longer than the rest.
                float mid = (from + to) * 0.5F;
                float lean = side * (0.62F * (1.0F - mid) * (1.0F - mid) + 0.22F - 0.24F * mid);
                float norm = (float) Math.sqrt(lean * lean + 1.0F);
                float flicker = 1.0F + shape.jitter() * 0.40F * (float) Math.sin(time * 17.0F + random * 40.0F);
                float reach = shape.spike() * scale * (0.45F + 1.5F * random * random) * (0.75F + mid * 0.7F)
                        * flicker * Math.min(1.0F, mid * 5.0F + 0.3F);
                float tx = (ax + bx) * 0.5F + lean / norm * reach;
                float ty = (ay + by) * 0.5F + reach / norm;
                quad(ax, ay, color, alphaA, tx, ty, color, alpha * 0.18F, tx, ty, color, alpha * 0.18F,
                        bx, by, color, alphaB);
            }
        }
        crown(shape, scale, color, alpha, time, seed, centerY);
    }

    /** The tall central flame that closes the top. */
    private void crown(AuraShape shape, float scale, int color, float alpha, float time, int seed, float centerY) {
        float base = 0.86F;
        float x = outlineX(shape, base) * scale;
        float y = outlineY(shape, base) * scale;
        float flicker = 1.0F + shape.jitter() * 0.3F * (float) Math.sin(time * 13.0F + seed);
        float tip = shape.height() * scale * 0.86F + shape.spike() * scale * 1.5F * flicker;
        float low = centerY + (y - centerY) * 0.72F;
        quad(-x, y, color, alpha, 0.0F, tip, color, alpha * 0.18F, 0.0F, tip, color, alpha * 0.18F, x, y, color, alpha);
        quad(-x * 0.72F, low, color, 0, -x, y, color, alpha, x, y, color, alpha, x * 0.72F, low, color, 0);
    }

    /** Thin spears of energy tearing up from the ground. Only an unmastered aura has them. */
    private void streaks(AuraShape shape, int color, float strength, float time, int seed) {
        int count = Math.round(14 * shape.streaks());
        for (int i = 0; i < count; i++) {
            float random = hash(seed + i * 101);
            float cycle = time * (1.1F + random) + hash(seed + i * 57);
            float life = cycle - (float) Math.floor(cycle);
            int burst = (int) Math.floor(cycle);
            float side = (i & 1) == 0 ? -1.0F : 1.0F;
            float x = side * shape.halfWidth() * (0.55F + 0.85F * hash(seed + i * 13 + burst * 17));
            float y = life * shape.height() * 0.55F;
            float length = 0.45F + 0.9F * random;
            float lean = side * length * 0.16F;
            float a = strength * shape.streaks() * (float) Math.sin(Math.PI * life) * 0.75F;
            float width = 0.022F + 0.022F * random;
            quad(x - width, y, color, 0, x, y + length * 0.3F, color, a, x + width, y, color, 0,
                    x, y, color, 0);
            quad(x - width, y + length * 0.3F, color, a, x + lean, y + length, color, 0, x + lean, y + length, color, 0,
                    x + width, y + length * 0.3F, color, a);
            quad(x - width, y, color, 0, x - width, y + length * 0.3F, color, a, x + width, y + length * 0.3F, color, a,
                    x + width, y, color, 0);
        }
    }

    private static float rise(float s) {
        return Math.min(1.0F, 0.15F + s * 3.2F);
    }

    private static float outlineX(AuraShape shape, float s) {
        double bulge = Math.pow(Math.max(0.0, Math.sin(Math.PI * Math.pow(s, 0.75))), 0.8);
        return shape.halfWidth() * (float) (bulge * (1.0 - 0.15 * s) + 0.30 * (1.0 - s) * (1.0 - s));
    }

    private static float outlineY(AuraShape shape, float s) {
        return 0.04F + shape.height() * 0.86F * s;
    }

    /** Pulls a valley toward the middle height without sinking it below the feet. */
    private static float lift(float y, float centerY, float notch) {
        return Math.max(0.04F, centerY + (y - centerY) * notch);
    }

    private void quad(float x1, float y1, int c1, float a1, float x2, float y2, int c2, float a2,
                      float x3, float y3, int c3, float a3, float x4, float y4, int c4, float a4) {
        vertex(x1, y1, c1, a1);
        vertex(x2, y2, c2, a2);
        vertex(x3, y3, c3, a3);
        vertex(x4, y4, c4, a4);
    }

    private void vertex(float x, float y, int color, float alpha) {
        sink.vertex(x, y, depth, (int) (Math.clamp(alpha, 0.0F, 1.0F) * 255) << 24 | color);
    }

    public static int lighten(int rgb, float amount) {
        int r = (rgb >> 16) & 255;
        int g = (rgb >> 8) & 255;
        int b = rgb & 255;
        r += (int) ((255 - r) * amount);
        g += (int) ((255 - g) * amount);
        b += (int) ((255 - b) * amount);
        return r << 16 | g << 8 | b;
    }

    public static int shade(int rgb, float amount) {
        int r = (int) (((rgb >> 16) & 255) * amount);
        int g = (int) (((rgb >> 8) & 255) * amount * amount);
        int b = (int) ((rgb & 255) * amount * amount);
        return r << 16 | g << 8 | b;
    }

    public static float hash(int value) {
        int x = value * 0x45d9f3b;
        x = ((x >>> 16) ^ x) * 0x45d9f3b;
        x = (x >>> 16) ^ x;
        return (x & 0xFFFF) / 65535.0F;
    }
}
