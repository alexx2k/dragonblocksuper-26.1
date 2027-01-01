package com.alex2k.dragonblocksuper.client.character;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import org.joml.Vector3f;

/**
 * One character's shape: parts that turn at their joints, each made of quads. Lengths are in blocks from the ground
 * between the feet, Y up, +Z forward and +X to the character's left. Written by {@code tools/chapter_1/install.py}.
 */
public final class CharacterMesh {
    private static final int VERSION = 1;
    /** x, y, z, u, v for each of four corners. */
    public static final int FLOATS_PER_QUAD = 20;

    /** @param parent index of the part it hangs from, always lower than its own, or -1 */
    public record Part(String name, int parent, Vector3f pivot, float[] limits, float[] corners, float[] normals,
                boolean[] glow, Vector3f size) {
        /** Keeps a turn within what the joint can do without tearing. Axis 0 is x. */
        float limit(int axis, float degrees) {
            return Math.clamp(degrees, limits[axis * 2], limits[axis * 2 + 1]);
        }
    }

    /** A point under a foot, used to keep the feet on the ground. */
    record Sole(int part, Vector3f at) {}

    public final Part[] parts;
    final Sole[] soles;
    /** How far the shape reaches from the middle, and its height. */
    final float reach;
    final float height;
    private final Map<String, Integer> index = new HashMap<>();

    private CharacterMesh(Part[] parts, Sole[] soles) {
        this.parts = parts;
        this.soles = soles;
        float reach = 0;
        float height = 0;
        for (int i = 0; i < parts.length; i++) {
            index.put(parts[i].name(), i);
            float[] corners = parts[i].corners();
            for (int c = 0; c < corners.length; c += 5) {
                reach = Math.max(reach, Math.max(Math.abs(corners[c]), Math.abs(corners[c + 2])));
                height = Math.max(height, corners[c + 1]);
            }
        }
        this.reach = reach;
        this.height = height;
    }

    /** The part's index, or -1 if this character has none by that name. */
    int find(String part) {
        return index.getOrDefault(part, -1);
    }

    public static CharacterMesh read(InputStream stream) throws IOException {
        var input = new DataInputStream(stream);
        if (input.readInt() != VERSION) {
            throw new IOException("Unknown character mesh version");
        }
        var parts = new Part[checked(input.readInt(), 512)];
        for (int i = 0; i < parts.length; i++) {
            String name = input.readUTF();
            int parent = input.readInt();
            if (parent >= i) {
                throw new IOException("Part " + name + " comes before its parent");
            }
            var pivot = readVector(input);
            var limits = new float[6];
            for (int k = 0; k < limits.length; k++) {
                limits[k] = input.readFloat();
            }
            int quads = checked(input.readInt(), 65536);
            var corners = new float[quads * FLOATS_PER_QUAD];
            var normals = new float[quads * 3];
            var glow = new boolean[quads];
            var low = new Vector3f(Float.MAX_VALUE);
            var high = new Vector3f(-Float.MAX_VALUE);
            for (int q = 0; q < quads; q++) {
                glow[q] = input.readBoolean();
                for (int k = 0; k < 3; k++) {
                    normals[q * 3 + k] = input.readFloat();
                }
                for (int k = 0; k < FLOATS_PER_QUAD; k++) {
                    corners[q * FLOATS_PER_QUAD + k] = input.readFloat();
                }
                for (int k = 0; k < FLOATS_PER_QUAD; k += 5) {
                    int at = q * FLOATS_PER_QUAD + k;
                    var corner = new Vector3f(corners[at], corners[at + 1], corners[at + 2]);
                    low.min(corner);
                    high.max(corner);
                }
            }
            parts[i] = new Part(name, parent, pivot, limits, corners, normals, glow, high.sub(low));
        }
        var soles = new Sole[checked(input.readInt(), 4096)];
        for (int i = 0; i < soles.length; i++) {
            soles[i] = new Sole(checked(input.readInt(), parts.length - 1), readVector(input));
        }
        return new CharacterMesh(parts, soles);
    }

    private static int checked(int count, int most) throws IOException {
        if (count < 0 || count > most) {
            throw new IOException("Invalid count " + count);
        }
        return count;
    }

    private static Vector3f readVector(DataInputStream input) throws IOException {
        return new Vector3f(input.readFloat(), input.readFloat(), input.readFloat());
    }
}
