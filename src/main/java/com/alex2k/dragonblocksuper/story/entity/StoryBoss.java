package com.alex2k.dragonblocksuper.story.entity;

import com.alex2k.dragonblocksuper.player.form.FormTraining;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;

/**
 * An enemy of the story. Only an encounter lets it be hurt, one hit takes at most a tenth of its health, and it never
 * dies: at zero {@link #isBeaten} turns true and the encounter plays its exit. It is deliberately not an
 * {@code Enemy}, so hits on it earn no Training Points and restarting the fight cannot farm them.
 * They do train a transformation.
 */
public abstract class StoryBoss extends PathfinderMob {
    private static final float LARGEST_HIT = 0.15F;

    private boolean fighting;
    private boolean beaten;

    protected StoryBoss(EntityType<? extends StoryBoss> type, Level level) {
        super(type, level);
    }

    public final void setFighting(boolean fighting) {
        this.fighting = fighting;
        if (!fighting) {
            setTarget(null);
        }
    }

    public final boolean isFighting() {
        return fighting;
    }

    public final boolean isBeaten() {
        return beaten;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            // The void or /kill. The encounter sees it is gone and starts over.
            discard();
            return true;
        }
        return fighting && !beaten && source.getEntity() instanceof ServerPlayer
                && super.hurtServer(level, source, amount);
    }

    @Override
    protected void actuallyHurt(ServerLevel level, DamageSource source, float amount) {
        float before = getHealth();
        super.actuallyHurt(level, source, amount);
        float after = Math.max(getHealth(), before - getMaxHealth() * LARGEST_HIT);
        if (after <= 0.01F) {
            beaten = true;
            // Never zero, or the normal death would begin.
            after = 1;
        }
        setHealth(after);
        if (source.getEntity() instanceof ServerPlayer player) {
            FormTraining.dealt(player, before - after);
        }
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceSquared) {
        return false;
    }

    @Override
    public boolean shouldShowName() {
        return true;
    }
}
