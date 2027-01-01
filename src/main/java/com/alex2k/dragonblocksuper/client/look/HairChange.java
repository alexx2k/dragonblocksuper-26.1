package com.alex2k.dragonblocksuper.client.look;

import com.alex2k.dragonblocksuper.player.form.PlayerForm;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * Hair on its way from one form to another.
 *
 * @param from  the form it starts from, or null for the player's own hair
 * @param shape how far the locks have risen into the new shape, from 0 to 1
 * @param length how far what hangs down the back has grown, from 0 to 1
 * @param color how far the new colour has come, from 0 at the roots to 1 at every tip
 * @param stir  how much the tips float, from 0 to 1
 * @param time  in ticks, for the floating
 */
public record HairChange(@Nullable PlayerForm from, float shape, float length, float color, float stir, float time) {
    /** Brows and eyes are painted on a picture, so they change in steps to need only a few. */
    private static final int STEPS = 10;

    int painted(int before, int after) {
        return mix(before, after, Math.round(color * STEPS) / (float) STEPS);
    }

    public static int mix(int from, int to, float amount) {
        int out = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            out |= Math.round(Mth.lerp(amount, from >> shift & 255, to >> shift & 255)) << shift;
        }
        return out;
    }
}
