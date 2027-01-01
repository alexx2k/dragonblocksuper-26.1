package com.alex2k.dragonblocksuper.client.ki;

import com.alex2k.dragonblocksuper.player.form.FormScene;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * A fighter breaking through to a new form: fists clenched and head bowed, curling up, then crying out with arms flung
 * down and wide. Where hair is growing the cry comes first and lasts through the burst.
 *
 * @param time  ticks since the scene began
 * @param pulse how strongly the new form shows through, from 0 to 1
 */
public record AwakeningFrame(FormScene scene, float time, float pulse) implements ArmFrame {
    private static final int SETTLE = 10;
    private static final int SETTLED = 28;
    /** How long the cry lasts after the burst, and the calm that follows. */
    private static final int CRY = 34;
    private static final int CALM = 18;

    // Fists beside the hips, elbows back.
    private static final Hands CLENCHED = hands(8.0F, 8.4F, -4.4F, 0.5F, 0.1F, 1);
    private static final Hands OPENING = hands(11.0F, 4.6F, -7.6F, 0.4F, 0.6F, 0.6F);
    private static final Hands CRYING = hands(10.6F, 8.6F, 1.2F, 0.4F, 0, 1);

    /** The same for both arms. */
    private static Hands hands(float x, float y, float z, float elbowX, float elbowY, float elbowZ) {
        return new Hands(new Vector3f(-x, y, z), new Vector3f(x, y, z), new Vector3f(-elbowX, elbowY, elbowZ),
                new Vector3f(elbowX, elbowY, elbowZ), 0);
    }

    private float curl() {
        return scene.grows() ? 0 : CastFrame.ease((time - scene.turn()) / 9);
    }

    private float cry() {
        return CastFrame.ease((time - scene.cry()) / 4);
    }

    @Override
    public float amount() {
        float in = CastFrame.ease((time - SETTLE) / (SETTLED - SETTLE));
        return in * (1 - CastFrame.ease((time - scene.burst() - CRY) / CALM));
    }

    @Override
    public Hands hands() {
        float effort = Mth.clamp((time - SETTLED) / (scene.turn() - SETTLED), 0, 1);
        Hands held = CLENCHED.mix(CastFrame.CROSSED, curl());
        float t = cry();
        // Round in front of the shoulders, not straight through them.
        Hands hands = t <= 0 ? held : held.mix(OPENING, t).mix(OPENING.mix(CRYING, t), t);
        return hands.shaken(time, t > 0 ? 0.20F : 0.06F + 0.16F * effort + 0.10F * pulse);
    }

    @Override
    public Stance stance() {
        // Thrown up a little each time it nearly breaks out.
        float held = Mth.lerp(curl(), 0.42F - 0.50F * pulse, 0.62F);
        return new Stance(Mth.lerp(cry(), held, -0.52F), 0.11F);
    }
}
