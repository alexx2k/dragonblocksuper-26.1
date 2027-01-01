package com.alex2k.dragonblocksuper.client.renderer;

import com.alex2k.dragonblocksuper.client.look.HairChange;
import com.alex2k.dragonblocksuper.client.renderer.PlayerHairLayer.Hair;
import com.alex2k.dragonblocksuper.client.renderer.PlayerHairLayer.Triangle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * Draws hair between two shapes. Styles whose forms are made of the same locks bend from one into the other. For the
 * rest the old locks reach for the nearest new ones, while the new ones push out from under them.
 */
final class HairMorph {
    /** Old locks end up just inside the new ones, which then hide them. */
    private static final float TUCKED = 0.90F;
    /** Where the head ends, in the head's own coordinates, and how much of the hair below is there from the start. */
    private static final float NAPE = -0.12F;
    private static final float STUB = 0.14F;
    private static final float FLOAT_HEIGHT = 0.11F;
    /** How long the colour takes from root to tip, as a share of the whole change. */
    private static final float CREEP = 0.55F;

    /** Where each triangle of one hair goes in another. Worked out once, as it means comparing every corner. */
    private static final Map<Pair, List<Triangle>> AIMS = new HashMap<>();

    private record Pair(Hair from, Hair to) {
        @Override
        public boolean equals(Object other) {
            return other instanceof Pair pair && pair.from == from && pair.to == to;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(from) * 31 + System.identityHashCode(to);
        }
    }

    interface Sink {
        void corner(Vector3f at, int argb, boolean isLong);
    }

    private final HairChange change;
    private final int before;
    private final int after;
    private final boolean isLong;
    private final Sink sink;

    HairMorph(HairChange change, int before, int after, boolean isLong, Sink sink) {
        this.change = change;
        this.before = before;
        this.after = after;
        this.isLong = isLong;
        this.sink = sink;
    }

    static void clear() {
        AIMS.clear();
    }

    void draw(Hair from, Hair to) {
        float shape = change.shape();
        if (from.faces().size() == to.faces().size()) {
            blend(from.faces(), to.faces(), shape);
            return;
        }
        blend(from.faces(), AIMS.computeIfAbsent(new Pair(from, to), HairMorph::aim), shape);
        float out = Mth.clamp((shape - 0.12F) / 0.88F, 0, 1);
        if (out > 0) {
            blend(shrunk(to.faces(), 0.45F), to.faces(), out);
        }
    }

    private void blend(List<Triangle> from, List<Triangle> to, float t) {
        for (int i = 0; i < from.size(); i++) {
            Triangle old = from.get(i);
            Triangle next = to.get(i);
            corner(old.a(), old, next.a(), next, t);
            corner(old.b(), old, next.b(), next, t);
            corner(old.c(), old, next.c(), next, t);
            // Quads are wanted, so the last corner comes twice.
            corner(old.c(), old, next.c(), next, t);
        }
    }

    private void corner(Vector3f old, Triangle oldFace, Vector3f next, Triangle nextFace, float t) {
        Vector3f at = new Vector3f(old).lerp(grown(next), t);
        float reach = Mth.clamp((at.distance(HairShading.HEAD_CENTER) - 0.28F) / 0.5F, 0, 1);
        float gold = Mth.clamp((change.color() * (1 + CREEP) - reach * CREEP), 0, 1);
        int dark = HairChange.mix(HairShading.color(before, old, oldFace.normal()),
                HairShading.color(before, next, nextFace.normal()), t);
        int light = HairChange.mix(HairShading.color(after, old, oldFace.normal()),
                HairShading.color(after, next, nextFace.normal()), t);
        // Tips float, each lock in its own time. Model height grows downward.
        float own = (float) Math.atan2(at.x, at.z) * 3;
        float rise = 0.55F + 0.45F * Mth.sin(change.time() * 0.33F + own);
        at.y -= FLOAT_HEIGHT * change.stir() * reach * reach * rise;
        at.x += 0.025F * change.stir() * reach * Mth.sin(change.time() * 0.47F + own * 2);
        sink.corner(at, HairChange.mix(dark, light, gold), isLong);
    }

    /** Hair that hangs below the nape starts short and close to the head. Locks keep their points while they grow. */
    private Vector3f grown(Vector3f at) {
        if (change.length() >= 1 || at.y <= NAPE) {
            return at;
        }
        // The middle runs ahead of the sides.
        float own = Mth.clamp(change.length() * 1.25F - 0.25F * Math.min(1, Math.abs(at.x) * 2), 0, 1);
        float much = Mth.clamp((at.y - NAPE) / 0.3F, 0, 1);
        float sway = 0.05F * Mth.sin(change.time() * 0.9F + at.y * 4) * own * (1 - own) * 4 * much;
        return new Vector3f(at.x + sway, NAPE + (at.y - NAPE) * Mth.lerp(own, STUB, 1),
                at.z * Mth.lerp(much * (1 - own), 1, 0.65F));
    }

    private static List<Triangle> shrunk(List<Triangle> faces, float size) {
        var out = new ArrayList<Triangle>(faces.size());
        for (Triangle face : faces) {
            out.add(new Triangle(pulled(face.a(), size), pulled(face.b(), size), pulled(face.c(), size), face.normal()));
        }
        return out;
    }

    private static Vector3f pulled(Vector3f point, float size) {
        return new Vector3f(point).sub(HairShading.HEAD_CENTER).mul(size).add(HairShading.HEAD_CENTER);
    }

    private static List<Triangle> aim(Pair pair) {
        var corners = new ArrayList<Vector3f>();
        pair.to.faces().forEach(face -> corners.addAll(List.of(face.a(), face.b(), face.c())));
        // Locks share their corners, so most answers are needed several times.
        var known = new HashMap<Vector3f, Vector3f>();
        var out = new ArrayList<Triangle>(pair.from.faces().size());
        for (Triangle face : pair.from.faces()) {
            out.add(new Triangle(known.computeIfAbsent(face.a(), at -> nearest(at, corners)),
                    known.computeIfAbsent(face.b(), at -> nearest(at, corners)),
                    known.computeIfAbsent(face.c(), at -> nearest(at, corners)), face.normal()));
        }
        return out;
    }

    /** The corner in the most similar direction from the head, with tips preferring tips and roots roots. */
    private static Vector3f nearest(Vector3f point, List<Vector3f> corners) {
        Vector3f way = new Vector3f(point).sub(HairShading.HEAD_CENTER);
        float far = way.length();
        way.div(Math.max(0.001F, far));
        Vector3f best = point;
        float least = Float.MAX_VALUE;
        Vector3f other = new Vector3f();
        for (Vector3f corner : corners) {
            other.set(corner).sub(HairShading.HEAD_CENTER);
            float length = other.length();
            float apart = other.div(Math.max(0.001F, length)).distanceSquared(way) + 2.5F * Mth.square(length - far);
            if (apart < least) {
                least = apart;
                best = corner;
            }
        }
        return pulled(best, TUCKED);
    }
}
