package com.alex2k.dragonblocksuper.entity.character;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** Client side only: what a character's body is in the middle of. It changes nothing but the picture. */
public final class CharacterMotion {
    private static final int FADE_TICKS = 5;
    /** Long enough for the longest change of form. */
    private static final int FORM_TICKS = 60;

    /** An action and when it began. A stopped one fades instead of snapping back. */
    public record Playing(String action, float tick, float strength) {}

    private int now;
    private String action;
    private int length;
    private int started;
    private String fading;
    private int fadingStarted;
    private int fadeStarted;
    private int form = -1;
    private int formerForm;
    private int formChanged;
    private float turning;
    private float turningBefore;
    private float air;
    private float airBefore;

    public void play(CharacterKind.Form form, String name) {
        Integer ticks = form.actions().get(name);
        if (ticks != null) {
            stop();
            action = name;
            length = ticks;
            started = now;
        }
    }

    public void stop() {
        if (action != null) {
            fading = action;
            fadingStarted = started;
            fadeStarted = now;
            action = null;
        }
    }

    public boolean isPlaying(String name) {
        return name.equals(action);
    }

    public boolean isBusy() {
        return action != null;
    }

    public void tick(LivingEntity entity, int currentForm) {
        now++;
        if (action != null && now - started >= length) {
            action = null;
        }
        if (fading != null && now - fadeStarted >= FADE_TICKS) {
            fading = null;
        }
        if (form < 0) {
            // First sight of it: this is simply how it looks.
            form = currentForm;
            formerForm = currentForm;
            formChanged = now - FORM_TICKS;
        } else if (form != currentForm) {
            formerForm = form;
            form = currentForm;
            formChanged = now;
            stop();
        }
        turningBefore = turning;
        turning += (Mth.wrapDegrees(entity.yBodyRot - entity.yBodyRotO) - turning) * 0.3F;
        airBefore = air;
        boolean flying = !entity.onGround() && !entity.isInWater() && !entity.isPassenger();
        air += ((flying ? 1 : 0) - air) * 0.35F;
    }

    public Playing playing(float partialTick) {
        return action == null ? null : new Playing(action, now - started + partialTick, 1);
    }

    public Playing fading(float partialTick) {
        return fading == null ? null : new Playing(fading, now - fadingStarted + partialTick,
                Math.max(0, 1 - (now - fadeStarted + partialTick) / FADE_TICKS));
    }

    public int form() {
        return Math.max(0, form);
    }

    public int formerForm() {
        return formerForm;
    }

    /** Ticks since the form changed. Very large if it never did. */
    public float formTicks(float partialTick) {
        return now - formChanged + partialTick;
    }

    public float turning(float partialTick) {
        return Mth.lerp(partialTick, turningBefore, turning);
    }

    public float air(float partialTick) {
        return Mth.lerp(partialTick, airBefore, air);
    }
}
