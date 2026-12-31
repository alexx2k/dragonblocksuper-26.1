package com.alex2k.dragonblocksuper.client.ki;

import com.alex2k.dragonblocksuper.client.aura.AuraMesh;

/** A ring of flames running outward over the ground, in three dimensions so it also works from inside. */
final class GroundFlames {
    interface Sink {
        void vertex(float x, float y, float z, int argb);
    }

    private GroundFlames() {
    }

    static void draw(Sink sink, float radius, float height, int color, float alpha, float time, int seed) {
        layer(sink, radius * 1.03F, height * 1.35F, AuraMesh.shade(color, 0.92F), alpha * 0.45F, time * 0.8F, seed + 7);
        layer(sink, radius, height, color, alpha * 0.8F, time, seed);
        layer(sink, radius * 0.97F, height * 0.55F, AuraMesh.lighten(color, 0.6F), alpha * 0.55F, time * 1.3F,
                seed + 13);
    }

    private static void layer(Sink sink, float radius, float height, int color, float alpha, float time, int seed) {
        int count = Math.clamp(Math.round(radius * 9), 14, 72);
        int solid = argb(color, alpha);
        int clear = argb(color, 0);
        int tip = argb(color, alpha * 0.1F);
        for (int i = 0; i < count; i++) {
            float random = AuraMesh.hash(seed * 31 + i * 7);
            float from = (float) (Math.PI * 2) * i / count + seed;
            float to = (float) (Math.PI * 2) * (i + 1) / count + seed;
            float mid = (from + to) / 2;
            float flicker = 0.75F + 0.25F * (float) Math.sin(time * (9 + 5 * random) + random * 40);
            float tall = height * (0.35F + 1.1F * random * random) * flicker;
            float ax = cos(from) * radius;
            float az = sin(from) * radius;
            float bx = cos(to) * radius;
            float bz = sin(to) * radius;
            float out = radius + tall * 0.55F;
            float tx = cos(mid) * out;
            float tz = sin(mid) * out;
            sink.vertex(ax, 0, az, solid);
            sink.vertex(tx, tall, tz, tip);
            sink.vertex(tx, tall, tz, tip);
            sink.vertex(bx, 0, bz, solid);
            // Light spilling back over the ground behind the front.
            sink.vertex(ax, 0.02F, az, solid);
            sink.vertex(ax * 0.72F, 0.02F, az * 0.72F, clear);
            sink.vertex(bx * 0.72F, 0.02F, bz * 0.72F, clear);
            sink.vertex(bx, 0.02F, bz, solid);
        }
    }

    private static int argb(int color, float alpha) {
        return (int) (Math.clamp(alpha, 0.0F, 1.0F) * 255) << 24 | color & 0xFFFFFF;
    }

    private static float cos(float value) {
        return (float) Math.cos(value);
    }

    private static float sin(float value) {
        return (float) Math.sin(value);
    }
}
