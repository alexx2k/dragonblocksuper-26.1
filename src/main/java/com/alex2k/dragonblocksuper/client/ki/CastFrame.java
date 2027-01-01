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
                        boolean firstPerson) implements ArmFrame {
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
    static final Hands CROSSED = hands(1.8F, 3.2F, -5.6F, -1.8F, 4.6F, -6.8F,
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

    // Fingers spread beside the brow, elbows out.
    private static final Hands BROW = hands(-4.9F, -2.6F, -5.4F, 4.9F, -2.6F, -5.4F,
            -1, 0.55F, 0.1F, 1, 0.55F, 0.1F, 0);
    private static final Hands DAZZLE = hands(-6.6F, -4.0F, -6.0F, 6.6F, -4.0F, -6.0F,
            -1, 0.45F, 0.1F, 1, 0.45F, 0.1F, 0);
    // A flat palm held high, then swung over and down like a throw.
    private static final Hands LIFTED = hands(-5.6F, -8.9F, -1.2F, 5.6F, -8.9F, -1.2F,
            -1, 0, 0.3F, 1, 0, 0.3F, 0);
    private static final Hands OVER = hands(-5.0F, -4.6F, -8.0F, 5.0F, -4.6F, -8.0F,
            -0.9F, 0.4F, 0, 0.9F, 0.4F, 0, 0);
    private static final Hands SWUNG = hands(-2.4F, 4.2F, -9.4F, 2.4F, 4.2F, -9.4F,
            -0.6F, 1, 0, 0.6F, 1, 0, 0);

    /** Ticks for one hand of a barrage to punch out and come back. */
    private static final float PUNCHES = 6;

    /** How far a hand of a barrage is out. The right one is furthest just as a bolt leaves it. */
    private float punch(boolean rightArm) {
        float turn = (time - 1.4F + (rightArm ? 0 : PUNCHES / 2)) / PUNCHES * Mth.TWO_PI;
        return ease(0.5F + 0.62F * Mth.cos(turn)) * ease(time / 1.5F);
    }

    @Override
    public boolean uses(boolean rightArm) {
        return !style.oneHanded() || rightArm == right;
    }

    @Override
    public Hands hands() {
        return switch (style) {
            case BLAST -> {
                Hands hands = COCKED.mix(PUNCHED, released ? ease(time / 1.8F) : 0);
                float twist = (right ? -0.28F : 0.28F) * (released ? ease(time / 1.8F) : 0);
                yield new Hands(hands.right(), hands.left(), hands.rightElbow(), hands.leftElbow(), twist);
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
            case BARRAGE -> {
                if (!released) {
                    yield strain(COCKED, 0.12F);
                }
                Hands one = COCKED.mix(PUNCHED, punch(true));
                Hands other = COCKED.mix(PUNCHED, punch(false));
                yield new Hands(one.right(), other.left(), one.rightElbow(), other.leftElbow(),
                        0.24F * (punch(false) - punch(true)));
            }
            case FLASH -> released ? BROW.mix(DAZZLE, ease(time / 2)) : strain(BROW, 0.08F);
            case DISC -> {
                float t = ease(time / 4.5F);
                Hands hands = released ? LIFTED.mix(OVER, t).mix(OVER.mix(SWUNG, t), t) : strain(LIFTED, 0.08F);
                float twist = (right ? -0.3F : 0.3F) * (released ? t : -0.4F);
                yield new Hands(hands.right(), hands.left(), hands.rightElbow(), hands.leftElbow(), twist);
            }
        };
    }

    @Override
    public float follow() {
        return switch (style) {
            case BLAST, BARRAGE -> 1;
            case FLASH -> 0.8F;
            case DISC -> released ? 0.7F * ease(time / 4.5F) : 0;
            case WAVE -> released ? ease(time / 3) : 0;
            case BOMB -> released ? 0.6F * ease(time / 5) : 0;
            case BURST -> 0;
        };
    }

    /** Holding power back takes effort. */
    private Hands strain(Hands hands, float strength) {
        return hands.shaken(time, Math.min(1, time / 20) * strength);
    }

    /** Where the gathered energy sits, in model pixels. */
    Vector3f energy(float radius) {
        Hands hands = hands();
        return switch (style) {
            case BLAST -> new Vector3f(right ? hands.right() : hands.left()).add(0, 0, -1.8F);
            case WAVE -> new Vector3f(hands.right()).add(hands.left()).mul(0.5F).add(released ? 0 : -0.6F, 0, -2.0F);
            case BOMB -> new Vector3f(0, -10.2F - radius * 16 / 0.9375F, -1.4F);
            case BURST -> new Vector3f(0, 7, 0);
            case BARRAGE -> new Vector3f(right ? hands.right() : hands.left()).add(0, 0, -1.8F);
            // Before the face, between the hands.
            case FLASH -> new Vector3f(0, -3.4F, -6.6F);
            case DISC -> new Vector3f(right ? hands.right() : hands.left()).add(0, -4.0F, 0);
        };
    }

    static float ease(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
