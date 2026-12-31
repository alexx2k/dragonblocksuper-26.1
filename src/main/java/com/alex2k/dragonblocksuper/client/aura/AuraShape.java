package com.alex2k.dragonblocksuper.client.aura;

/**
 * The look of an aura at a given refinement, from 0 (raw: huge, ragged and fast) to 1 (mastered: close, fine and
 * calm). Tune the two ends here.
 */
record AuraShape(float halfWidth, float height, float spike, int tongues, float flow, float jitter, float alpha,
                 float ragged, float streaks) {
    private static final AuraShape RAW = new AuraShape(1.15F, 3.0F, 0.85F, 9, 2.4F, 1.0F, 0.80F, 0.20F, 1.0F);
    private static final AuraShape REFINED = new AuraShape(0.70F, 2.35F, 0.24F, 15, 0.9F, 0.18F, 0.72F, 0.07F, 0.0F);

    static AuraShape at(float refinement) {
        float t = Math.clamp(refinement, 0.0F, 1.0F);
        return new AuraShape(mix(RAW.halfWidth, REFINED.halfWidth, t), mix(RAW.height, REFINED.height, t),
                mix(RAW.spike, REFINED.spike, t), Math.round(mix(RAW.tongues, REFINED.tongues, t)),
                mix(RAW.flow, REFINED.flow, t), mix(RAW.jitter, REFINED.jitter, t), mix(RAW.alpha, REFINED.alpha, t),
                mix(RAW.ragged, REFINED.ragged, t), mix(RAW.streaks, REFINED.streaks, t));
    }

    /**
     * Charging Ki flares the aura: it throbs, grows and roughens, and ground streaks return even when mastered.
     * The faster flow comes from the renderer's animation clock.
     */
    AuraShape surged(float surge, float time) {
        float throb = 1.0F + 0.07F * surge * (float) Math.sin(time * 14.0F);
        return new AuraShape(halfWidth * (1.0F + 0.30F * surge) * throb, height * (1.0F + 0.22F * surge) * throb,
                spike * (1.0F + 0.90F * surge) + 0.08F * surge, tongues, flow, jitter + 0.9F * surge,
                Math.min(1.0F, alpha * (1.0F + 0.25F * surge)), ragged + 0.09F * surge,
                Math.max(streaks, surge));
    }

    private static float mix(float from, float to, float t) {
        return from + (to - from) * t;
    }
}
