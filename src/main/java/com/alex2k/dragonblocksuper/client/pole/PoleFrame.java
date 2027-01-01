package com.alex2k.dragonblocksuper.client.pole;

import com.alex2k.dragonblocksuper.client.ki.ArmFrame;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * Both hands on the Power Pole, in the pixels of the player model. The hand that carries it stays at the back.
 *
 * @param pulled  how far the hands are drawn back for a thrust, from 0 to 1
 * @param pushed  how far they are thrust out
 * @param planted how far the pole stands on the ground in front instead
 * @param foot    which way its foot is then, seen from the hands
 * @param inside  seen through the fighter's own eyes, where the hands are held up into view
 */
public record PoleFrame(float amount, float pulled, float pushed, float planted, Vector3f foot, boolean mirrored,
                        boolean inside, float time) implements ArmFrame {
    static final Vector3f DOWN = new Vector3f(0, 1, 0);
    private static final Hands READY = hands(-1.2F, 6.8F, -4.4F, -8.4F, 0.45F);
    private static final Hands BACK = hands(-2.4F, 7.4F, -3.7F, -7.5F, 0.75F);
    private static final Hands OUT = hands(-0.6F, 5.6F, -5.0F, -8.8F, 0.25F);
    /** Between the fists when one is above the other. */
    private static final Vector3f UPRIGHT = new Vector3f(-1.6F, 4.9F, -7.3F);
    private static final Vector3f UP_INTO_VIEW = new Vector3f(0, -4.8F, -0.8F);
    private static final float APART = 2.5F;

    private static Hands hands(float x, float y, float rear, float front, float twist) {
        return new Hands(new Vector3f(x, y, rear), new Vector3f(x, y, front), new Vector3f(-1, 0.7F, 0.6F),
                new Vector3f(1, 0.9F, 0.2F), twist);
    }

    @Override
    public Hands hands() {
        var hands = READY.mix(BACK, pulled).mix(OUT, pushed);
        if (planted > 0) {
            Vector3f down = new Vector3f(mirrored ? -foot.x : foot.x, foot.y, foot.z).mul(APART);
            hands = hands.mix(new Hands(new Vector3f(UPRIGHT).sub(down), new Vector3f(UPRIGHT).add(down),
                    new Vector3f(-1, 0.6F, 0.4F), new Vector3f(1, 0.8F, 0.3F), 0.4F), planted);
        }
        if (pulled > 0.95F && pushed == 0) {
            // Fully wound up, and eager to go.
            float shake = Mth.sin(time * 2.1F) * 0.12F;
            hands = new Hands(new Vector3f(hands.right()).add(0, 0, shake), new Vector3f(hands.left()).add(0, 0, shake),
                    hands.rightElbow(), hands.leftElbow(), hands.twist());
        }
        if (inside) {
            hands = new Hands(new Vector3f(hands.right()).add(UP_INTO_VIEW), new Vector3f(hands.left()).add(UP_INTO_VIEW),
                    hands.rightElbow(), hands.leftElbow(), hands.twist());
        }
        return mirrored ? new Hands(flip(hands.left()), flip(hands.right()), flip(hands.leftElbow()),
                flip(hands.rightElbow()), -hands.twist()) : hands;
    }

    /** For left-handed fighters. */
    private static Vector3f flip(Vector3f at) {
        return new Vector3f(-at.x, at.y, at.z);
    }

    @Override
    public float follow() {
        return 1 - planted;
    }
}
