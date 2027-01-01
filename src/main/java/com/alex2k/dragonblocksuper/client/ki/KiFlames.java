package com.alex2k.dragonblocksuper.client.ki;

import com.alex2k.dragonblocksuper.client.aura.AuraMesh;
import com.alex2k.dragonblocksuper.move.MoveTrim;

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

    /**
     * Energy in the shape and with the trail a player chose. The plain ones are {@link #orb}.
     *
     * @param length how far the trail reaches back, in the same measure as the radius
     */
    public void energy(MoveTrim trim, float x, float y, float radius, int color, int core, float alpha, float time,
                       int seed, float tailX, float tailY, float tail, float length) {
        if (length > 0 && tail > 0.05F && trim.trail() != MoveTrim.Trail.FLAMES) {
            streak(trim.trail(), x, y, tailX, tailY, length * Math.min(1, tail), radius, color, core, alpha, time,
                    seed, true);
            tail *= 0.35F;
        }
        switch (trim.form()) {
            case ROUND -> orb(x, y, radius, color, core, alpha, time, seed, tailX, tailY, tail);
            case LANCE -> lance(x, y, radius, color, core, alpha, time, seed, tailX, tailY, tail);
            case STAR -> star(x, y, radius, color, core, alpha, time, seed);
            case RING -> hoop(x, y, radius, color, core, alpha, time, seed, tailX, tailY, tail);
        }
    }

    /** Long and pointed the way it flies. Upright while it is held still. */
    private void lance(float x, float y, float radius, int color, int core, float alpha, float time, int seed,
                       float tailX, float tailY, float tail) {
        boolean still = tailX * tailX + tailY * tailY < 0.01F;
        float backX = still ? 0 : tailX;
        float backY = still ? 1 : tailY;
        float stretch = 0.35F + 0.65F * Math.min(1, tail * 3);
        ring(x, y, radius * 0.75F, radius * 0.6F, 11, AuraMesh.shade(color, 0.92F), alpha * 0.5F, time, seed, backX,
                backY, 0.6F + tail);
        for (int layer = 0; layer < 3; layer++) {
            float size = radius * (layer == 0 ? 1.25F : layer == 1 ? 0.9F : 0.5F);
            int rgb = layer == 0 ? color : layer == 1 ? AuraMesh.lighten(color, 0.6F) : core;
            float a = alpha * (layer == 0 ? 0.85F : 0.95F);
            float front = size * (1 + 1.5F * stretch);
            float rear = size * (1 + 2.6F * stretch) * (1 + 0.08F * sin(time * 21 + layer));
            float side = size * 0.72F;
            quad(x - backX * front, y - backY * front, rgb, a, x - backY * side, y + backX * side, rgb, a,
                    x + backX * rear, y + backY * rear, rgb, layer == 2 ? 0 : a * 0.15F,
                    x + backY * side, y - backX * side, rgb, a);
        }
        glow(x, y, radius * 0.55F, core, alpha);
    }

    /** Points turning slowly round a bright heart. */
    private void star(float x, float y, float radius, int color, int core, float alpha, float time, int seed) {
        for (int layer = 0; layer < 3; layer++) {
            float size = radius * (layer == 0 ? 1 : layer == 1 ? 0.78F : 0.46F);
            int rgb = layer == 0 ? color : layer == 1 ? AuraMesh.lighten(color, 0.6F) : core;
            float a = alpha * (layer == 0 ? 0.85F : 0.9F);
            float spin = time * (layer == 1 ? -1.6F : 2.4F) + seed;
            for (int i = 0; i < 6; i++) {
                float mid = spin + angle(i, 6);
                float half = (float) Math.PI / 6;
                float tip = size * ((i & 1) == 0 ? 2.15F : 1.6F) * (1 + 0.07F * sin(time * 15 + i * 2));
                quad(x, y, rgb, a, x + cos(mid - half) * size * 0.72F, y + sin(mid - half) * size * 0.72F, rgb, a,
                        x + cos(mid) * tip, y + sin(mid) * tip, rgb, a * 0.35F,
                        x + cos(mid + half) * size * 0.72F, y + sin(mid + half) * size * 0.72F, rgb, a);
            }
        }
        glow(x, y, radius * 0.7F, core, alpha);
    }

    /** A burning ring round a small spark. */
    private void hoop(float x, float y, float radius, int color, int core, float alpha, float time, int seed,
                      float tailX, float tailY, float tail) {
        ring(x, y, radius * 1.18F, radius * 0.75F, 15, AuraMesh.shade(color, 0.92F), alpha * 0.6F, time, seed, tailX,
                tailY, tail);
        band(x, y, radius * 0.60F, color, alpha * 0.25F, radius * 0.86F, color, alpha);
        band(x, y, radius * 0.86F, core, alpha, radius * 1.04F, core, alpha);
        band(x, y, radius * 1.04F, color, alpha, radius * 1.24F, color, alpha * 0.55F);
        glow(x, y, radius * (0.36F + 0.05F * sin(time * 12)), core, alpha);
    }

    /**
     * What a player's move leaves behind it, or what runs along a beam.
     *
     * @param tapers thinning out toward the end, as behind a bolt
     */
    private void streak(MoveTrim.Trail trail, float x, float y, float wayX, float wayY, float length, float width,
                        int color, int core, float alpha, float time, int seed, boolean tapers) {
        int pale = AuraMesh.lighten(color, 0.6F);
        switch (trail) {
            case FLAMES -> {
            }
            case RIBBON -> {
                for (int layer = 0; layer < 3; layer++) {
                    float half = width * (layer == 0 ? 0.95F : layer == 1 ? 0.62F : 0.30F);
                    int rgb = layer == 0 ? color : layer == 1 ? pale : core;
                    float reach = length * (layer == 0 ? 1 : layer == 1 ? 0.85F : 0.7F);
                    float a = alpha * (layer == 0 ? 0.55F : 0.75F);
                    quad(x - wayY * half, y + wayX * half, rgb, a, x + wayY * half, y - wayX * half, rgb, a,
                            x + wayX * reach, y + wayY * reach, rgb, 0, x + wayX * reach, y + wayY * reach, rgb, 0);
                }
            }
            case SPARKS -> {
                int count = tapers ? 14 : Math.clamp(Math.round(length * 2.2F), 8, 60);
                for (int i = 0; i < count; i++) {
                    float random = AuraMesh.hash(seed * 17 + i * 29);
                    float cycle = time * (1.6F + random) + random * 7;
                    float life = cycle - (float) Math.floor(cycle);
                    float other = AuraMesh.hash(seed + i * 41 + (int) Math.floor(cycle) * 13) * 2 - 1;
                    float along = tapers ? length * life : length * AuraMesh.hash(seed + i * 53
                            + (int) Math.floor(cycle) * 7);
                    float aside = tapers ? other * width * (0.7F + 1.3F * life)
                            : Math.signum(other) * width * (0.9F + 1.7F * life);
                    float size = width * (tapers ? 0.30F : 0.22F) * (1 - life * 0.7F);
                    float px = x + wayX * along - wayY * aside;
                    float py = y + wayY * along + wayX * aside;
                    float a = alpha * (1 - life * life);
                    int rgb = (i & 1) == 0 ? core : pale;
                    quad(px - size, py, rgb, a, px, py - size * 1.5F, rgb, a, px + size, py, rgb, a, px, py + size * 1.5F,
                            rgb, a);
                }
            }
            case SPIRAL -> {
                int steps = Math.clamp(Math.round(length / Math.max(0.05F, width) * 2.4F), 10, 120);
                float turns = 1.9F / Math.max(0.12F, width);
                for (int strand = 0; strand < 2; strand++) {
                    float phase = strand * (float) Math.PI - time * 15 + seed;
                    for (int i = 0; i < steps; i++) {
                        float from = length * i / steps;
                        float to = length * (i + 1) / steps;
                        float fadeA = tapers ? 1 - (float) i / steps : 1;
                        float fadeB = tapers ? 1 - (float) (i + 1) / steps : 1;
                        float swing = width * (tapers ? 1.15F : 1.55F);
                        float a = sin(from * turns + phase) * swing * (tapers ? 0.45F + 0.55F * fadeA : opening(from));
                        float b = sin(to * turns + phase) * swing * (tapers ? 0.45F + 0.55F * fadeB : opening(to));
                        // Thinner where it passes behind.
                        float thick = width * 0.17F * (0.75F + 0.25F * cos(from * turns + phase));
                        int rgb = strand == 0 ? core : pale;
                        quad(x + wayX * from - wayY * (a - thick), y + wayY * from + wayX * (a - thick), rgb,
                                alpha * fadeA, x + wayX * from - wayY * (a + thick), y + wayY * from + wayX * (a + thick),
                                rgb, alpha * fadeA, x + wayX * to - wayY * (b + thick), y + wayY * to + wayX * (b + thick),
                                rgb, alpha * fadeB, x + wayX * to - wayY * (b - thick), y + wayY * to + wayX * (b - thick),
                                rgb, alpha * fadeB);
                    }
                }
            }
        }
    }

    /**
     * A spinning disc.
     *
     * @param squash how much of it is seen: 1 from above, near 0 from the side
     */
    public void blade(float x, float y, float radius, float squash, int color, int core, float alpha, float time) {
        int teeth = 14;
        float spin = time * 19;
        for (int layer = 0; layer < 2; layer++) {
            float outside = radius * (layer == 0 ? 1.12F : 1);
            int rgb = layer == 0 ? color : AuraMesh.lighten(color, 0.55F);
            for (int i = 0; i < teeth; i++) {
                float from = spin + angle(i, teeth);
                float to = spin + angle(i + 1, teeth);
                float in = outside * 0.86F;
                quad(x, y, rgb, alpha * 0.55F, x + cos(from) * in, y + sin(from) * in * squash, rgb, alpha * 0.9F,
                        x + cos(from + 0.12F) * outside, y + sin(from + 0.12F) * outside * squash, rgb,
                        alpha * (layer == 0 ? 0.35F : 0.95F),
                        x + cos(to) * in, y + sin(to) * in * squash, rgb, alpha * 0.9F);
            }
        }
        for (int i = 0; i < 20; i += 2) {
            float a = angle(i, 20);
            float b = angle(i + 1, 20);
            float c = angle(i + 2, 20);
            float in = radius * 0.52F;
            quad(x, y, core, alpha, x + cos(a) * in, y + sin(a) * in * squash, core, alpha * 0.75F,
                    x + cos(b) * in, y + sin(b) * in * squash, core, alpha * 0.75F,
                    x + cos(c) * in, y + sin(c) * in * squash, core, alpha * 0.75F);
        }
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
    public void beam(MoveTrim trim, float length, float width, int color, int core, float alpha, float time, int seed) {
        if (length < 0.05F) {
            return;
        }
        ribbon(length, width * 1.7F, AuraMesh.shade(color, 0.92F), alpha * 0.38F, 0, time, 0.10F);
        boolean flames = trim.trail() == MoveTrim.Trail.FLAMES;
        if (flames) {
            edges(length, width * 1.10F, AuraMesh.shade(color, 0.92F), alpha * 0.45F, time * 0.85F, seed + 7, 1.35F);
        }
        ribbon(length, width, color, alpha * 0.85F, alpha * 0.85F, time, 0.06F);
        if (flames) {
            edges(length, width, color, alpha * 0.85F, time, seed, 1.0F);
        } else if (trim.trail() == MoveTrim.Trail.RIBBON) {
            // A smooth sheath, brighter at its rim.
            ribbonFade(length, width * 1.05F, width * 1.55F, AuraMesh.lighten(color, 0.3F), alpha * 0.8F, time, 0.06F);
        }
        ribbon(length, width * 0.80F, AuraMesh.lighten(color, 0.6F), alpha * 0.75F, 0, time, 0.08F);
        ribbon(length, width * 0.42F, core, alpha, alpha * 0.92F, time, 0.10F);
        ribbonFade(length, width * 0.42F, width * 0.66F, core, alpha * 0.92F, time, 0.10F);
        // The head pushes through the air, its flames swept back.
        if (!flames) {
            streak(trim.trail() == MoveTrim.Trail.RIBBON ? MoveTrim.Trail.FLAMES : trim.trail(), 0, 0, 1, 0, length,
                    width, color, core, alpha, time, seed, false);
        }
        switch (trim.form()) {
            case ROUND -> orb(length, 0, width * 1.75F, color, core, alpha, time, seed + 3, -1, 0, 0.9F);
            case LANCE -> lance(length, 0, width * 1.6F, color, core, alpha, time, seed + 3, -1, 0, 0.9F);
            case STAR -> star(length, 0, width * 1.7F, color, core, alpha, time, seed + 3);
            case RING -> {
                hoops(length, width, color, core, alpha, time);
                orb(length, 0, width * 1.5F, color, core, alpha, time, seed + 3, -1, 0, 0.9F);
            }
        }
    }

    /** Rings round the beam, seen from the side, rushing along it. */
    private void hoops(float length, float width, int color, int core, float alpha, float time) {
        float gap = Math.max(width * 4.5F, length / 40);
        float offset = (time * 13) % gap;
        for (float at = offset; at < length; at += gap) {
            float tall = width * 1.95F * opening(at);
            float thin = width * 0.42F;
            float a = alpha * Math.min(1, (length - at) / gap);
            for (int layer = 0; layer < 2; layer++) {
                float out = layer == 0 ? 1 : 0.62F;
                int rgb = layer == 0 ? color : core;
                quad(at - thin * out, 0, rgb, a, at, tall * out + thin, rgb, a * 0.8F, at + thin * out, 0, rgb, a,
                        at, -tall * out - thin, rgb, a * 0.8F);
            }
        }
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
    public void shell(MoveTrim trim, float radius, int color, int core, float alpha, float flash, float clear, float time, int seed) {
        int count = Math.clamp(Math.round(14 + radius * 5), 16, 48);
        float spike = Math.max(0.25F, radius * 0.24F);
        switch (trim.form()) {
            case ROUND -> {
            }
            case LANCE -> {
                count = count * 3 / 2;
                spike *= 1.7F;
            }
            case STAR -> {
                count = Math.max(9, count / 3);
                spike *= 2.1F;
            }
            case RING -> {
                // A second ring runs ahead of the first.
                band(0, 0, radius * 1.16F, color, alpha * 0.10F, radius * 1.24F, core, alpha * 0.85F);
                band(0, 0, radius * 1.24F, core, alpha * 0.85F, radius * 1.32F, color, 0);
                spike *= 0.55F;
            }
        }
        if (trim.trail() == MoveTrim.Trail.SPARKS) {
            sparks(radius, spike, core, AuraMesh.lighten(color, 0.6F), alpha, time, seed);
        } else if (trim.trail() == MoveTrim.Trail.SPIRAL) {
            swirl(radius, core, AuraMesh.lighten(color, 0.6F), alpha, time, seed);
        } else if (trim.trail() == MoveTrim.Trail.RIBBON) {
            spike *= 0.4F;
            band(0, 0, radius * 0.98F, color, alpha * 0.7F, radius * 1.22F, color, 0);
        }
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

    private void sparks(float radius, float spike, int core, int pale, float alpha, float time, int seed) {
        for (int i = 0; i < 26; i++) {
            float random = AuraMesh.hash(seed + i * 31);
            float at = angle(i, 26) + random;
            float cycle = time * (1.2F + random) + random * 5;
            float life = cycle - (float) Math.floor(cycle);
            float far = radius * (0.95F + 0.40F * life);
            float size = Math.min(0.22F, spike * 0.30F) * (1 - 0.7F * life);
            float px = cos(at) * far;
            float py = sin(at) * far;
            float a = alpha * (1 - life * life);
            quad(px - size, py, core, a, px, py - size * 1.5F, pale, a, px + size, py, core, a, px, py + size * 1.5F, pale,
                    a);
        }
    }

    private void swirl(float radius, int core, int pale, float alpha, float time, int seed) {
        for (int arm = 0; arm < 5; arm++) {
            float start = angle(arm, 5) + time * 3 + seed;
            for (int i = 0; i < 12; i++) {
                float a = start + i * 0.14F;
                float b = start + (i + 1) * 0.14F;
                float ra = radius * (0.55F + 0.055F * i);
                float rb = radius * (0.55F + 0.055F * (i + 1));
                float thick = radius * 0.035F;
                float fade = alpha * sin((float) Math.PI * (i + 0.5F) / 12) * 0.9F;
                quad(cos(a) * (ra - thick), sin(a) * (ra - thick), core, fade, cos(a) * (ra + thick),
                        sin(a) * (ra + thick), pale, fade, cos(b) * (rb + thick), sin(b) * (rb + thick), pale, fade,
                        cos(b) * (rb - thick), sin(b) * (rb - thick), core, fade);
            }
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
