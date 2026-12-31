package com.alex2k.dragonblocksuper.client.renderer;

import com.alex2k.dragonblocksuper.client.character.CharacterRenderer;
import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.story.entity.BearThief;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/** Adds the warning glow before the chop. */
public final class BearThiefRenderer extends CharacterRenderer<BearThief> {
    public BearThiefRenderer(EntityRendererProvider.Context context) {
        super(context, CharacterKind.BEAR_THIEF);
    }

    @Override
    public void extractRenderState(BearThief entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        float windUp = entity.windUpProgress(partialTick);
        // Lit from within as the warning builds, so it reads at night too.
        state.lightCoords = LightCoordsUtil.lightCoordsWithEmission(state.lightCoords, Math.round(windUp * 15));
        state.flash = glow(windUp);
    }

    /** Pulses brighter and brighter, and stays bright once the aim locks halfway. The same look as the Saibaman's. */
    private static float glow(float windUp) {
        if (windUp <= 0) {
            return 0;
        }
        float pulse = windUp >= 0.5F ? 1.0F : 0.65F + 0.35F * Mth.sin(windUp * Mth.TWO_PI * 6);
        return 0.25F + 0.5F * windUp * pulse;
    }
}
