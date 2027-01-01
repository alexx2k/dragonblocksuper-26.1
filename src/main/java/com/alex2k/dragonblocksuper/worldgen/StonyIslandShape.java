package com.alex2k.dragonblocksuper.worldgen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/**
 * The form of the island, worked out from its seed alone. Chunks are built one at a time and in any order, so nothing
 * here may depend on the world.
 */
final class StonyIslandShape {
    /** Everything stays inside this. Structures may reach no further than eight chunks. */
    static final int RADIUS = 112;
    private static final int BEACH = 9;
    private static final int TERRACE = 5;
    private static final double LAKE_RADIUS = 14;

    /** A rock tower: narrow in the waist, wider at the flat top. */
    record Spire(int x, int z, double radius, int bottom, int top) {
        double radiusAt(double part) {
            double waist = 0.72 + 0.42 * Math.pow(Math.abs(part - 0.42) / 0.58, 1.6);
            return radius * (part > 0.86 ? waist + 0.22 : waist);
        }
    }

    enum Kind { TREE, BONES, SKULL, CAMP }

    record Feature(Kind kind, int x, int z, int seed) {
    }

    private final int sea;
    private final int middleX;
    private final int middleZ;
    private final SimplexNoise coast;
    private final SimplexNoise hills;
    private final SimplexNoise detail;
    private final int lakeX;
    private final int lakeZ;
    final List<Spire> spires = new ArrayList<>();
    final List<Feature> features = new ArrayList<>();

    StonyIslandShape(long seed, int middleX, int middleZ, int sea) {
        this.middleX = middleX;
        this.middleZ = middleZ;
        this.sea = sea;
        var random = RandomSource.create(seed);
        coast = new SimplexNoise(random);
        hills = new SimplexNoise(random);
        detail = new SimplexNoise(random);
        double way = random.nextDouble() * Math.PI * 2;
        lakeX = middleX + (int) (Math.cos(way) * 26);
        lakeZ = middleZ + (int) (Math.sin(way) * 26);
        placeSpires(random);
        placeFeatures(random);
    }

    private void placeSpires(RandomSource random) {
        for (int i = 0; i < 400 && spires.size() < 19; i++) {
            int x = middleX + random.nextInt(181) - 90;
            int z = middleZ + random.nextInt(181) - 90;
            double radius = 2.6 + Math.pow(random.nextDouble(), 1.8) * 5.4;
            if (inland(x, z) < 8 + radius || fromLake(x, z) < 2.1 + radius / LAKE_RADIUS
                    || spires.stream().anyMatch(o -> Math.hypot(o.x - x, o.z - z) < 13 + o.radius + radius)) {
                continue;
            }
            int bottom = ground(x, z);
            spires.add(new Spire(x, z, radius, bottom, bottom + 9 + (int) (radius * 2.4) + random.nextInt(9)));
        }
    }

    private void placeFeatures(RandomSource random) {
        add(random, Kind.CAMP, 1, 12, 0, 9);
        add(random, Kind.BONES, 3, 10, 0, 9);
        add(random, Kind.SKULL, 2, 10, 0, 6);
        add(random, Kind.TREE, 11, 6, 1.25, 6);
    }

    /** @param lake the closest it may be to the lake, in lake radii. Trees also stay within 2.5 of it */
    private void add(RandomSource random, Kind kind, int count, int coastDistance, double lake, double room) {
        for (int i = 0, placed = 0; i < 600 && placed < count; i++) {
            int spread = kind == Kind.TREE ? 36 : 84;
            int x = (kind == Kind.TREE ? lakeX : middleX) + random.nextInt(spread * 2 + 1) - spread;
            int z = (kind == Kind.TREE ? lakeZ : middleZ) + random.nextInt(spread * 2 + 1) - spread;
            double fromLake = fromLake(x, z);
            if (inland(x, z) < coastDistance || fromLake < Math.max(lake, kind == Kind.TREE ? 0 : 1.8)
                    || kind == Kind.TREE && fromLake > 2.5 || !isLevel(x, z, kind == Kind.TREE ? 1 : 4)
                    || spires.stream().anyMatch(o -> Math.hypot(o.x - x, o.z - z) < room + o.radius)
                    || features.stream().anyMatch(o -> Math.hypot(o.x - x, o.z - z) < room)) {
                continue;
            }
            features.add(new Feature(kind, x, z, random.nextInt()));
            placed++;
        }
    }

    private boolean isLevel(int x, int z, int around) {
        int here = ground(x, z);
        for (int dx = -around; dx <= around; dx += around) {
            for (int dz = -around; dz <= around; dz += around) {
                if (Math.abs(ground(x + dx, z + dz) - here) > 1) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Blocks from the waterline, negative in the sea. */
    double inland(int x, int z) {
        double dx = x - middleX;
        double dz = z - middleZ;
        double distance = Math.sqrt(dx * dx + dz * dz);
        double cos = distance == 0 ? 1 : dx / distance;
        double sin = distance == 0 ? 0 : dz / distance;
        double edge = 80 + 12 * coast.getValue(cos * 1.1, sin * 1.1) + 5 * coast.getValue(cos * 3 + 40, sin * 3);
        return edge - distance;
    }

    /** Distance from the middle of the lake, in lake radii. */
    double fromLake(int x, int z) {
        return Math.hypot(x - lakeX, z - lakeZ) / LAKE_RADIUS + 0.13 * detail.getValue(x / 11.0, z / 11.0);
    }

    /** The highest solid block of the ground, without spires. */
    int ground(int x, int z) {
        double inland = inland(x, z);
        if (inland < 0) {
            return Mth.floor(sea - 2 + inland * 2.3);
        }
        double beach = sea - 1 + Math.min(inland, BEACH) * 0.28;
        double height = beach;
        if (inland > BEACH) {
            double noise = 0.5 + 0.42 * hills.getValue(x / 74.0, z / 74.0) + 0.05 * hills.getValue(x / 21.0 + 70, z / 21.0);
            double steps = Math.max(0, noise) * 3.2;
            int step = Mth.floor(steps);
            // Flat land, then a short steep rise to the next terrace.
            double rise = smooth((steps - step - 0.86) / 0.14);
            height = beach + 1 + 3 * smooth((inland - BEACH) / 5) + (step + rise) * TERRACE * smooth((inland - BEACH - 8) / 14)
                    + detail.getValue(x / 15.0, z / 15.0) * 0.8;
        }
        double lake = fromLake(x, z);
        if (lake < 3.1) {
            height = Mth.lerp(smooth((lake - 1.9) / 1.2), Math.min(height, sea + 1.2), height);
        }
        if (lake < 1.15) {
            height = Mth.lerp(smooth((1.15 - lake) / 0.75), height, sea - 6);
        }
        return Mth.floor(height);
    }

    static double smooth(double t) {
        double x = Mth.clamp(t, 0, 1);
        return x * x * (3 - 2 * x);
    }

    double wobble(int x, int y, int z) {
        return detail.getValue(x / 7.0, y / 9.0, z / 7.0);
    }

    double patches(int x, int z) {
        return detail.getValue(x / 13.0 + 200, z / 13.0);
    }
}
