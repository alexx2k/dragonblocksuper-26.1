package com.alex2k.dragonblocksuper.client.ki;

import com.alex2k.dragonblocksuper.client.aura.AuraMesh;

/**
 * Attacks drawn in the language of the aura: flat flames in layers, deep colour behind and pale in front, around a
 * bright middle, with no outline. Each shape is built in a flat plane, so the world and the menus share it.
 * Layers are drawn from the back to the front.
 */
public final class KiFlames {
    /** A beam has its full thickness this far from the hands. */
    static final float BEAM_OPENS = 2.5F;

    private final AuraMesh.Sink sink;

    public KiFlames(AuraMesh.Sink sink) {
        this.sink = sink;
    }

    /**
     * A ball with flames all round. With a tail they stream away in that direction, like a comet.
     *
     * @param tailX and tailY which way the flames stream, as a unit vector
     * @param tail  how strongly, from 0
     */
    public void orb(float x, float y, float radius, int color, int core, float alpha, float time, int seed,
                    float tailX, float tailY, float tail) {
        ring(x, y, radius * 1.18F, radius * 0.95F, 13, AuraMesh.shade(color, 0.92F), alpha * 0.50F, time * 0.8F,
                seed + 7, tailX, tailY, tail * 1.25F);
        disc(x, y, radius * 1.02F, color, alpha * 0.80F, color, alpha * 0.80F);
        ring(x, y, radius, radius * 0.62F, 15, color, alpha * 0.85F, time, seed, tailX, tailY, tail);
        ring(x, y, radius * 0.74F, radius * 0.42F, 11, AuraMesh.lighten(color, 0.6F), alpha * 0.60F, time * 1.3F,
                seed + 13, tailX, tailY, tail * 0.7F);
        glow(x, y, radius * 0.86F, core, alpha);
    }

    /** A solid middle that melts into whatever is around it. */
    public void glow(float x, float y, float radius, int color, float alpha) {
        disc(x, y, radius * 0.58F, color, alpha, color, alpha * 0.96F);
        band(x, y, radius * 0.58F, color, alpha * 0.96F, radius, color, 0);
    }

    private void disc(float x, float y, float radius, int inner, float innerAlpha, int outer, float outerAlpha) {
        for (int i = 0; i < 20; i += 2) {
            float a = angle(i, 20);
            float b = angle(i + 1, 20);
            float c = angle(i + 2, 20);
            quad(x, y, inner, innerAlpha, x + cos(a) * radius, y + sin(a) * radius, outer, outerAlpha,
                    x + cos(b) * radius, y + sin(b) * radius, outer, outerAlpha,
                    x + cos(c) * radius, y + sin(c) * radius, outer, outerAlpha);
        }
    }

    private void band(float x, float y, float inside, int inner, float innerAlpha, float outside, int outer,
                      float outerAlpha) {
        for (int i = 0; i < 20; i++) {
            float a = angle(i, 20);
            float b = angle(i + 1, 20);
            quad(x + cos(a) * inside, y + sin(a) * inside, inner, innerAlpha,
                    x + cos(a) * outside, y + sin(a) * outside, outer, outerAlpha,
                    x + cos(b) * outside, y + sin(b) * outside, outer, outerAlpha,
                    x + cos(b) * inside, y + sin(b) * inside, inner, innerAlpha);
        }
    }

    /** Flames standing on a circle, each its own length, licking in and out. */
    private void ring(float x, float y, float radius, float spike, int count, int color, float alpha, float time,
                      int seed, float tailX, float tailY, float tail) {
        float spin = time * 0.35F + seed;
        for (int i = 0; i < count; i++) {
            float random = AuraMesh.hash(seed * 31 + i * 7);
            float from = spin + angle(i, count);
            float to = spin + angle(i + 1, count);
            float mid = (from + to) / 2;
            float outX = cos(mid);
            float outY = sin(mid);
            float along = outX * tailX + outY * tailY;
            float flicker = 0.72F + 0.28F * sin(time * (9 + 5 * random) + random * 40);
            float reach = spike * (0.35F + 1.1F * random * random) * flicker
                    * (1 + tail * Math.max(0, along) * 2.6F) * (1 - Math.min(0.75F, tail) * Math.max(0, -along));
            float pull = Math.min(1, tail) * (0.55F + 0.45F * Math.max(0, along));
            float wayX = outX * (1 - pull) + tailX * pull;
            float wayY = outY * (1 - pull) + tailY * pull;
            float norm = Math.max(0.2F, (float) Math.sqrt(wayX * wayX + wayY * wayY));
            // Lean each flame a little round the ball, so they curl instead of standing like spikes on a wheel.
            float lean = 0.25F * (random - 0.35F) * (1 - pull);
            float tipX = x + outX * radius + (wayX / norm - outY * lean) * reach;
            float tipY = y + outY * radius + (wayY / norm + outX * lean) * reach;
            quad(x + cos(from) * radius, y + sin(from) * radius, color, alpha, tipX, tipY, color, alpha * 0.12F,
                    tipX, tipY, color, alpha * 0.12F, x + cos(to) * radius, y + sin(to) * radius, color, alpha);
        }
    }

    /**
     * A beam along x, from 0 to its length. Flames run along both edges the way it travels.
     *
     * @param width half its thickness
     */
    public void beam(float length, float width, int color, int core, float alpha, float time, int seed) {
        if (length < 0.05F) {
            return;
        }
        ribbon(length, width * 1.7F, AuraMesh.shade(color, 0.92F), alpha * 0.38F, 0, time, 0.10F);
        edges(length, width * 1.10F, AuraMesh.shade(color, 0.92F), alpha * 0.45F, time * 0.85F, seed + 7, 1.35F);
        ribbon(length, width, color, alpha * 0.85F, alpha * 0.85F, time, 0.06F);
        edges(length, width, color, alpha * 0.85F, time, seed, 1.0F);
        ribbon(length, width * 0.80F, AuraMesh.lighten(color, 0.6F), alpha * 0.75F, 0, time, 0.08F);
        ribbon(length, width * 0.42F, core, alpha, alpha * 0.92F, time, 0.10F);
        ribbonFade(length, width * 0.42F, width * 0.66F, core, alpha * 0.92F, time, 0.10F);
        // The head pushes through the air, its flames swept back.
        orb(length, 0, width * 1.75F, color, core, alpha, time, seed + 3, -1, 0, 0.9F);
    }

    /** Half thickness along the beam: narrow at the hands, then full, with a pulse running down it. */
    private static float swell(float x, float time, float pulse) {
        return opening(x) * (1 + pulse * sin(x * 2.1F - time * 26));
    }

    static float opening(float x) {
        return Math.clamp(0.26F + x * 0.30F, 0, 1);
    }

    private void ribbon(float length, float width, int color, float middleAlpha, float edgeAlpha, float time,
                        float pulse) {
        int steps = steps(length);
        for (int i = 0; i < steps; i++) {
            float a = length * i / steps;
            float b = length * (i + 1) / steps;
            float wa = width * swell(a, time, pulse);
            float wb = width * swell(b, time, pulse);
            for (int side = -1; side <= 1; side += 2) {
                quad(a, 0, color, middleAlpha, a, wa * side, color, edgeAlpha, b, wb * side, color, edgeAlpha,
                        b, 0, color, middleAlpha);
            }
        }
    }

    private void ribbonFade(float length, float inside, float outside, int color, float alpha, float time,
                            float pulse) {
        int steps = steps(length);
        for (int i = 0; i < steps; i++) {
            float a = length * i / steps;
            float b = length * (i + 1) / steps;
            float sa = swell(a, time, pulse);
            float sb = swell(b, time, pulse);
            for (int side = -1; side <= 1; side += 2) {
                quad(a, inside * sa * side, color, alpha, a, outside * sa * side, color, 0,
                        b, outside * sb * side, color, 0, b, inside * sb * side, color, alpha);
            }
        }
    }

    private static int steps(float length) {
        return Math.clamp((int) Math.ceil(length / 0.5F), 3, 96);
    }

    private void edges(float length, float width, int color, float alpha, float time, int seed, float scale) {
        float pitch = Math.max(width * 1.5F, length / 90);
        float travel = time * 11;
        int first = (int) Math.floor(travel / pitch);
        float offset = travel - first * pitch;
        for (float at = offset - pitch; at < length; at += pitch) {
            int id = Math.round((at - offset) / pitch) - first;
            for (int side = -1; side <= 1; side += 2) {
                float from = Math.clamp(at, 0, length);
                float to = Math.clamp(at + pitch, 0, length);
                if (to - from < 0.01F) {
                    continue;
                }
                float random = AuraMesh.hash(seed * 31 + id * 2 + side);
                float flicker = 0.75F + 0.25F * sin(time * 17 + random * 40);
                float grow = swell((from + to) / 2, time, 0);
                float out = width * (0.30F + 0.95F * random * random) * flicker * scale * grow;
                float tipX = to + width * (0.5F + 1.6F * random) * scale;
                float tipY = side * (width * grow + out);
                quad(from, side * width * swell(from, time, 0.06F) * 0.96F, color, alpha, tipX, tipY, color,
                        alpha * 0.12F, tipX, tipY, color, alpha * 0.12F,
                        to, side * width * swell(to, time, 0.06F) * 0.96F, color, alpha);
            }
        }
    }

    /**
     * A growing shell seen from outside: flames round a circle, clear in the middle like the aura.
     *
     * @param flash how bright the middle still is, from 1 down to 0
     * @param clear how far the flash may reach, so that it does not end in a straight cut on the ground
     */
    public void shell(float radius, int color, int core, float alpha, float flash, float clear, float time, int seed) {
        int count = Math.clamp(Math.round(14 + radius * 5), 16, 48);
        float spike = Math.max(0.25F, radius * 0.24F);
        band(0, 0, radius * 0.62F, color, 0, radius * 1.02F, AuraMesh.shade(color, 0.92F), alpha * 0.40F);
        ring(0, 0, radius * 1.02F, spike * 1.5F, count, AuraMesh.shade(color, 0.92F), alpha * 0.45F, time * 0.8F,
                seed + 7, 0, 1, 0.18F);
        band(0, 0, radius * 0.72F, AuraMesh.lighten(color, 0.6F), alpha * 0.06F, radius * 0.94F, color, alpha * 0.75F);
        ring(0, 0, radius * 0.94F, spike, count + 3, color, alpha * 0.75F, time, seed, 0, 1, 0.18F);
        ring(0, 0, radius * 0.86F, spike * 0.6F, count - 3, AuraMesh.lighten(color, 0.6F), alpha * 0.5F, time * 1.3F,
                seed + 13, 0, 1, 0.12F);
        if (flash > 0) {
            glow(0, 0, Math.min(clear, radius * (0.45F + 0.40F * flash)), core, alpha * flash);
        }
    }

    /** Points of light rushing in from all round to where energy gathers. */
    public void gather(float x, float y, float from, float to, int color, float alpha, float time, int seed) {
        for (int i = 0; i < 12; i++) {
            float random = AuraMesh.hash(seed + i * 57);
            float cycle = time * (1.1F + 0.7F * random) + random * 9;
            int burst = (int) Math.floor(cycle);
            float life = cycle - burst;
            float at = AuraMesh.hash(seed + i * 13 + burst * 17) * (float) (Math.PI * 2);
            float far = from + (to - from) * life * life;
            float tail = far + (from - to) * 0.22F * (0.4F + life);
            float width = 0.016F * (float) Math.sqrt(Math.max(0.2F, from));
            float a = alpha * sin((float) Math.PI * life);
            float outX = cos(at);
            float outY = sin(at);
            quad(x + outX * tail, y + outY * tail, color, 0, x + outX * far - outY * width, y + outY * far + outX * width,
                    color, a, x + outX * (far - width * 2), y + outY * (far - width * 2), color, a,
                    x + outX * far + outY * width, y + outY * far - outX * width, color, a);
        }
    }

    private void quad(float x1, float y1, int c1, float a1, float x2, float y2, int c2, float a2,
                      float x3, float y3, int c3, float a3, float x4, float y4, int c4, float a4) {
        vertex(x1, y1, c1, a1);
        vertex(x2, y2, c2, a2);
        vertex(x3, y3, c3, a3);
        vertex(x4, y4, c4, a4);
    }

    private void vertex(float x, float y, int color, float alpha) {
        sink.vertex(x, y, 0, (int) (Math.clamp(alpha, 0.0F, 1.0F) * 255) << 24 | color & 0xFFFFFF);
    }

    private static float angle(int index, int count) {
        return (float) (Math.PI * 2) * index / count;
    }

    private static float cos(float value) {
        return (float) Math.cos(value);
    }

    private static float sin(float value) {
        return (float) Math.sin(value);
    }
}
