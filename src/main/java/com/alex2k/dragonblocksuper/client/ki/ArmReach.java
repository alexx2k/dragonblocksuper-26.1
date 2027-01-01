package com.alex2k.dragonblocksuper.client.ki;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Finds how a shoulder turns and an elbow bends so the hand ends up where it should. Everything is in the pixels of the
 * player model: x to the fighter's left, y down, z backward.
 *
 * @param shoulder turns the arm, which hangs straight down when untouched
 * @param bend     the elbow in radians. Never above 0, as an elbow only folds one way
 */
public record ArmReach(Quaternionf shoulder, float bend) {
    private static final float UPPER = 4;
    private static final float FOREARM = 6;

    /** @param elbow roughly which way the elbow should point */
    public static ArmReach to(Vector3f from, Vector3f hand, Vector3f elbow) {
        Vector3f way = new Vector3f(hand).sub(from);
        // Never fully locked, never folded further than the sleeve can follow.
        float distance = Math.clamp(way.length(), 6.3F, UPPER + FOREARM - 0.02F);
        way.normalize();
        float upperAngle = (float) Math.acos(Math.clamp(
                (UPPER * UPPER + distance * distance - FOREARM * FOREARM) / (2 * UPPER * distance), -1.0F, 1.0F));
        float fold = (float) (Math.PI - Math.acos(Math.clamp(
                (UPPER * UPPER + FOREARM * FOREARM - distance * distance) / (2 * UPPER * FOREARM), -1.0F, 1.0F)));
        Vector3f out = new Vector3f(elbow).sub(new Vector3f(way).mul(elbow.dot(way)));
        if (out.lengthSquared() < 1.0E-4F) {
            out.set(0, 0, 1).sub(new Vector3f(way).mul(way.z));
        }
        out.normalize();
        Vector3f upper = new Vector3f(way).mul((float) Math.cos(upperAngle))
                .add(new Vector3f(out).mul((float) Math.sin(upperAngle))).normalize();
        // The forearm folds toward the front of the arm, which is its own -z.
        Vector3f front = new Vector3f(way).sub(new Vector3f(upper).mul(way.dot(upper)));
        if (front.lengthSquared() < 1.0E-6F) {
            front.set(out).negate();
        }
        Vector3f back = front.normalize().negate();
        Vector3f side = new Vector3f(upper).cross(back);
        return new ArmReach(new Matrix3f(side, upper, back).getNormalizedRotation(new Quaternionf()), -fold);
    }
}
