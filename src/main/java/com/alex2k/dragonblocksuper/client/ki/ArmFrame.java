package com.alex2k.dragonblocksuper.client.ki;

import net.minecraft.util.Mth;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** One moment of a pose that {@link CastPose} can put on a fighter. */
public interface ArmFrame {
    /** Hands and elbows in model pixels, for a fighter looking straight ahead. */
    record Hands(Vector3f right, Vector3f left, Vector3f rightElbow, Vector3f leftElbow, float twist) {
        public Hands mix(Hands to, float t) {
            return new Hands(new Vector3f(right).lerp(to.right, t), new Vector3f(left).lerp(to.left, t),
                    new Vector3f(rightElbow).lerp(to.rightElbow, t), new Vector3f(leftElbow).lerp(to.leftElbow, t),
                    Mth.lerp(t, twist, to.twist));
        }

        /** Trembles with effort. */
        Hands shaken(float time, float strength) {
            float shake = Mth.sin(time * 2.3F) * strength;
            float sway = Mth.cos(time * 3.1F) * strength;
            return new Hands(new Vector3f(right).add(shake, sway, 0), new Vector3f(left).add(shake, -sway, 0),
                    rightElbow, leftElbow, twist);
        }
    }

    /**
     * The rest of the body, where a pose needs more than arms.
     *
     * @param headPitch where the head looks, whatever the player looks at. Positive is down
     * @param spread    how far each leg is set out to its side
     * @param sit       how far the legs are stretched out in front to sit on the ground
     */
    record Stance(float headPitch, float spread, float sit) {
        public Stance(float headPitch, float spread) {
            this(headPitch, spread, 0);
        }
    }

    Hands hands();

    /** How far into the pose, from 0 to 1, so it eases in and out. */
    float amount();

    default boolean uses(boolean rightArm) {
        return true;
    }

    /** Whether the hands follow the view up and down. */
    default float follow() {
        return 0;
    }

    default @Nullable Stance stance() {
        return null;
    }
}
