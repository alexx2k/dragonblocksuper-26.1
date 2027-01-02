package com.alex2k.dragonblocksuper.client.character;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/** How every part of one character is turned at one moment. */
final class CharacterPose {
    /** Rotation in degrees (applied x, then y, then z), offset in blocks, then stretch around the joint. */
    private static final int CHANNELS = 9;

    final CharacterMesh mesh;
    private final float[] values;
    /** How much of each part the current clip controls. */
    private final float[] held;
    /** A staff: stays upright, in the hand or standing on the ground beside it. */
    private int staff = -1;
    private float letGo;
    private float planted;

    CharacterPose(CharacterMesh mesh) {
        this.mesh = mesh;
        values = new float[mesh.parts.length * CHANNELS];
        held = new float[mesh.parts.length];
        for (int i = 0; i < mesh.parts.length; i++) {
            stretch(i, 1, 1, 1);
        }
    }

    boolean isLeg(int part) {
        String name = mesh.parts[part].name();
        return name.endsWith("thigh") || name.endsWith("shin") || name.endsWith("foot");
    }

    void turn(String part, float x, float y, float z) {
        turn(mesh.find(part), x, y, z);
    }

    /** Adds to the part's rotation. Parts this character lacks are ignored. */
    void turn(int part, float x, float y, float z) {
        if (part >= 0) {
            values[part * CHANNELS] += x;
            values[part * CHANNELS + 1] += y;
            values[part * CHANNELS + 2] += z;
        }
    }

    void move(int part, float x, float y, float z) {
        if (part >= 0) {
            values[part * CHANNELS + 3] += x;
            values[part * CHANNELS + 4] += y;
            values[part * CHANNELS + 5] += z;
        }
    }

    /** Stretches this part alone. Whatever hangs from it keeps its size. */
    void stretch(int part, float x, float y, float z) {
        if (part >= 0) {
            values[part * CHANNELS + 6] = x;
            values[part * CHANNELS + 7] = y;
            values[part * CHANNELS + 8] = z;
        }
    }

    /** Replaces the part's rotation and offset in proportion to the weight. The target is already multiplied by it. */
    void blend(int part, float[] target, float share, float weight) {
        for (int c = 0; c < 6; c++) {
            int at = part * CHANNELS + c;
            values[at] = values[at] * (1 - weight) + target[c] * share;
        }
        held[part] = Math.max(held[part], weight);
    }

    float angle(int part, int axis) {
        return part < 0 ? 0 : values[part * CHANNELS + axis];
    }

    float lift(int part) {
        return values[part * CHANNELS + 4];
    }

    float held(int part) {
        return part < 0 ? 0 : held[part];
    }

    /**
     * @param letGo 0 while held, 1 once it stands by itself
     * @param planted 1 to keep its foot on the ground and let the hand slide along it
     */
    void keepUpright(int part, float letGo, float planted) {
        staff = part;
        this.letGo = letGo;
        this.planted = planted;
    }

    /** @param leaping leaves the legs out */
    void limit(boolean leaping) {
        for (int part = 0; part < mesh.parts.length; part++) {
            if (leaping && isLeg(part)) {
                continue;
            }
            for (int axis = 0; axis < 3; axis++) {
                int at = part * CHANNELS + axis;
                values[at] = mesh.parts[part].limit(axis, values[at]);
            }
        }
    }

    /** The place of every part, without its own stretch. */
    Matrix4f[] joints() {
        var out = new Matrix4f[mesh.parts.length];
        for (int i = 0; i < out.length; i++) {
            var part = mesh.parts[i];
            Vector3f pivot = part.pivot();
            int at = i * CHANNELS;
            var own = part.parent() < 0 ? new Matrix4f() : new Matrix4f(out[part.parent()]);
            out[i] = own.translate(pivot.x + values[at + 3], pivot.y + values[at + 4], pivot.z + values[at + 5])
                    .rotateZYX((float) Math.toRadians(values[at + 2]), (float) Math.toRadians(values[at + 1]),
                            (float) Math.toRadians(values[at]))
                    .translate(-pivot.x, -pivot.y, -pivot.z);
            if (i == staff) {
                Vector3f hand = out[i].transformPosition(pivot, new Vector3f());
                hand.y += (pivot.y - hand.y) * planted;
                hand.lerp(new Vector3f(pivot).add(-0.22F, 0, 0.3F), letGo);
                out[i] = new Matrix4f().translation(hand.sub(pivot));
            }
        }
        return out;
    }

    /** What to draw each part with. */
    Matrix4f[] matrices() {
        var out = joints();
        for (int i = 0; i < out.length; i++) {
            int at = i * CHANNELS + 6;
            if (values[at] != 1 || values[at + 1] != 1 || values[at + 2] != 1) {
                Vector3f pivot = mesh.parts[i].pivot();
                out[i].translate(pivot.x, pivot.y, pivot.z).scale(values[at], values[at + 1], values[at + 2])
                        .translate(-pivot.x, -pivot.y, -pivot.z);
            }
        }
        return out;
    }

    /** Lowest point under the feet, or 0 for a character without legs. */
    float lowestSole() {
        if (mesh.soles.length == 0) {
            return 0;
        }
        var joints = matrices();
        float low = Float.MAX_VALUE;
        for (var sole : mesh.soles) {
            low = Math.min(low, joints[sole.part()].transformPosition(sole.at(), new Vector3f()).y);
        }
        return low;
    }
}
