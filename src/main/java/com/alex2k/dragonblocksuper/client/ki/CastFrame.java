package com.alex2k.dragonblocksuper.client.ki;

import com.alex2k.dragonblocksuper.move.MoveStyle;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * One moment of a fighter using a move: where the hands are, how the body turns, and where the energy is. The world,
 * first person and the menu preview all ask this, so they never disagree.
 *
 * @param released false while charging
 * @param time     ticks since that began
 * @param amount   how far into the pose, from 0 to 1, so it eases in and out
 * @param right    which hand throws a blast
 * @param firstPerson for the fighter's own view, where hands at the hip would be out of sight
 */
public record CastFrame(MoveStyle style, boolean released, float time, float amount, boolean right,
                        boolean firstPerson) {
    /** Hands and elbows in model pixels, for a fighter looking straight ahead. */
    record Hands(Vector3f right, Vector3f left, Vector3f rightElbow, Vector3f leftElbow, float twist) {
        Hands mix(Hands to, float t) {
            return new Hands(new Vector3f(right).lerp(to.right, t), new Vector3f(left).lerp(to.left, t),
                    new Vector3f(rightElbow).lerp(to.rightElbow, t), new Vector3f(leftElbow).lerp(to.leftElbow, t),
                    Mth.lerp(t, twist, to.twist));
        }
    }

    private static Hands hands(float rx, float ry, float rz, float lx, float ly, float lz,
                               float rex, float rey, float rez, float lex, float ley, float lez, float twist) {
        return new Hands(new Vector3f(rx, ry, rz), new Vector3f(lx, ly, lz), new Vector3f(rex, rey, rez),
                new Vector3f(lex, ley, lez), twist);
    }

    // Cupped at the right hip, body wound up.
    private static final Hands HIP = hands(-5.6F, 9.6F, -1.0F, -3.4F, 8.2F, -4.0F,
            -0.5F, 0.1F, 1, 0.5F, 1, 0.2F, 0.5F);
    private static final Hands HIP_IN_VIEW = hands(-7.4F, 3.6F, -5.4F, -5.0F, 1.6F, -9.0F,
            -0.6F, 0.6F, 0.8F, 0.2F, 1, 0, 0.9F);
    // Heels of the hands together, straight ahead.
    private static final Hands THRUST = hands(-1.5F, 1.6F, -9.3F, 1.5F, 1.6F, -9.3F,
            -0.6F, 1, 0, 0.6F, 1, 0, 0);
    // Reaching up, palms to the sky.
    private static final Hands OVERHEAD = hands(-4.4F, -7.6F, -1.4F, 4.4F, -7.6F, -1.4F,
            -1, 0, 0.2F, 1, 0, 0.2F, 0);
    private static final Hands THROWN = hands(-2.6F, 4.6F, -9.0F, 2.6F, 4.6F, -9.0F,
            -0.8F, 0.6F, 0, 0.8F, 0.6F, 0, 0);
    // Fists crossed before the chest, holding it in.
    private static final Hands CROSSED = hands(1.8F, 3.2F, -5.6F, -1.8F, 4.6F, -6.8F,
            -0.9F, 0.7F, 0.1F, 0.9F, 0.7F, 0.1F, 0);
    private static final Hands OPENING = hands(-12.0F, 3.4F, -9.0F, 12.0F, 3.4F, -9.0F,
            -0.3F, 0.7F, 0.6F, 0.3F, 0.7F, 0.6F, 0);
    private static final Hands FLUNG = hands(-13.2F, 5.4F, 1.6F, 13.2F, 5.4F, 1.6F,
            0, 0.3F, 1, 0, 0.3F, 1, 0);
    // The blast's own hand. The other arm is left alone.
    private static final Hands COCKED = hands(-4.6F, 4.4F, -4.4F, 4.6F, 4.4F, -4.4F,
            -0.5F, 0.7F, 0.8F, 0.5F, 0.7F, 0.8F, 0);
    private static final Hands PUNCHED = hands(-3.6F, 1.8F, -9.7F, 3.6F, 1.8F, -9.7F,
            -0.5F, 1, 0, 0.5F, 1, 0, 0);

    boolean uses(boolean rightArm) {
        return style != MoveStyle.BLAST || rightArm == right;
    }

    Hands hands() {
        return switch (style) {
            case BLAST -> {
                Hands hands = COCKED.mix(PUNCHED, released ? ease(time / 1.8F) : 0);
                float twist = (right ? -0.28F : 0.28F) * (released ? ease(time / 1.8F) : 0);
                yield new Hands(hands.right, hands.left, hands.rightElbow, hands.leftElbow, twist);
            }
            case WAVE -> {
                Hands hip = firstPerson ? HIP_IN_VIEW : HIP;
                yield released ? hip.mix(THRUST, ease(time / 3)) : strain(hip, 0.12F);
            }
            case BOMB -> released ? OVERHEAD.mix(THROWN, ease(time / 5)) : strain(OVERHEAD, 0.10F);
            case BURST -> {
                float t = ease(time / 3.5F);
                // Round in front of the shoulders, not straight through them.
                yield released ? CROSSED.mix(OPENING, t).mix(OPENING.mix(FLUNG, t), t) : strain(CROSSED, 0.16F);
            }
        };
    }

    /** Whether the hands follow the view up and down. */
    float follow() {
        return switch (style) {
            case BLAST -> 1;
            case WAVE -> released ? ease(time / 3) : 0;
            case BOMB -> released ? 0.6F * ease(time / 5) : 0;
            case BURST -> 0;
        };
    }

    /** Holding power back takes effort. */
    private Hands strain(Hands hands, float strength) {
        float grow = Math.min(1, time / 20) * strength;
        float shake = Mth.sin(time * 2.3F) * grow;
        float sway = Mth.cos(time * 3.1F) * grow;
        return new Hands(new Vector3f(hands.right).add(shake, sway, 0), new Vector3f(hands.left).add(shake, -sway, 0),
                hands.rightElbow, hands.leftElbow, hands.twist);
    }

    /** Where the gathered energy sits, in model pixels. */
    Vector3f energy(float radius) {
        Hands hands = hands();
        return switch (style) {
            case BLAST -> new Vector3f(right ? hands.right : hands.left).add(0, 0, -1.8F);
            case WAVE -> new Vector3f(hands.right).add(hands.left).mul(0.5F).add(released ? 0 : -0.6F, 0, -2.0F);
            case BOMB -> new Vector3f(0, -10.2F - radius * 16 / 0.9375F, -1.4F);
            case BURST -> new Vector3f(0, 7, 0);
        };
    }

    static float ease(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
