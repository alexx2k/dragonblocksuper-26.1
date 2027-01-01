package com.alex2k.dragonblocksuper.story.entity;

import com.alex2k.dragonblocksuper.ModSounds;
import java.util.EnumSet;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The overhead chop: glow, lock the aim halfway, hit a short line in front, then stay stuck. From the aim lock a
 * walking player covers more than three blocks and needs about one, so no dodge is required.
 */
final class BearChopGoal extends Goal {
    // Placeholders until balancing.
    private static final double START_RANGE_SQUARED = 2.8 * 2.8;
    private static final int AIM_LOCK_TICK = BearThief.WIND_UP_TICKS / 2;
    private static final int STUCK_TICKS = 40;
    private static final int COOLDOWN_TICKS = 60;
    private static final double LENGTH = 3.0;
    private static final double HALF_WIDTH = 0.6;
    private static final float DAMAGE = 6.0F;
    // Same orange as the Saibaman's strong hit, so the warning means the same thing everywhere.
    private static final DustParticleOptions WARNING_PARTICLE = new DustParticleOptions(0xFF7A1E, 0.9F);

    private final BearThief bear;
    private LivingEntity target;
    private Vec3 aim = Vec3.ZERO;
    private int ticks;
    private long nextChopTick;

    BearChopGoal(BearThief bear) {
        this.bear = bear;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity candidate = bear.getTarget();
        return bear.isFighting() && candidate != null && bear.level().getGameTime() >= nextChopTick && bear.onGround()
                && bear.distanceToSqr(candidate) <= START_RANGE_SQUARED && bear.getSensing().hasLineOfSight(candidate);
    }

    @Override
    public boolean canContinueToUse() {
        return bear.isFighting() && ticks <= BearThief.WIND_UP_TICKS + STUCK_TICKS;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        target = bear.getTarget();
        ticks = 0;
        aimAtTarget();
        bear.getNavigation().stop();
        bear.setWindingUp(true);
    }

    @Override
    public void stop() {
        bear.setWindingUp(false);
        target = null;
        nextChopTick = bear.level().getGameTime() + COOLDOWN_TICKS;
    }

    @Override
    public void tick() {
        if (!(bear.level() instanceof ServerLevel level)) {
            return;
        }
        if (ticks < BearThief.WIND_UP_TICKS) {
            windUp(level);
        } else if (ticks == BearThief.WIND_UP_TICKS) {
            chop(level);
        } else if (ticks % 5 == 0) {
            level.sendParticles(ParticleTypes.CRIT, bear.getX(), bear.getY() + bear.getBbHeight() + 0.2, bear.getZ(),
                    3, 0.25, 0.05, 0.25, 0.02);
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
        bear.setYRot(yaw);
        bear.setYBodyRot(yaw);
        bear.getLookControl().setLookAt(bear.getEyePosition().add(aim.scale(3)));
        ticks++;
    }

    private void windUp(ServerLevel level) {
        if (ticks < AIM_LOCK_TICK && target != null) {
            aimAtTarget();
        }
        if (ticks % 5 == 0) {
            bear.playSound(ModSounds.GADGET_WARNING.get(), 1.0F, 0.6F + ticks * 0.04F);
        }
        if (ticks % 2 == 0) {
            level.sendParticles(WARNING_PARTICLE, bear.getX(), bear.getY(0.7), bear.getZ(), 2 + ticks / 6,
                    0.3, 0.45, 0.3, 0.01);
        }
        if (ticks >= AIM_LOCK_TICK && ticks % 3 == 0) {
            // Marks the ground that is about to be hit.
            for (double along = 0.8; along <= LENGTH; along += 0.55) {
                Vec3 spot = bear.position().add(aim.scale(along));
                level.sendParticles(WARNING_PARTICLE, spot.x, spot.y + 0.1, spot.z, 2, 0.25, 0.02, 0.25, 0);
            }
        }
    }

    private void chop(ServerLevel level) {
        bear.setWindingUp(false);
        bear.swing(InteractionHand.MAIN_HAND);
        bear.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.5F);
        Vec3 end = bear.position().add(aim.scale(LENGTH * 0.7));
        level.sendParticles(ParticleTypes.EXPLOSION, end.x, end.y + 0.3, end.z, 1, 0, 0, 0, 0);
        for (Player player : level.getEntitiesOfClass(Player.class, bear.getBoundingBox().inflate(LENGTH + 1),
                bear::canAttack)) {
            Vec3 offset = player.position().subtract(bear.position());
            double reach = player.getBbWidth() / 2;
            double along = offset.x * aim.x + offset.z * aim.z;
            double aside = Math.abs(offset.x * aim.z - offset.z * aim.x);
            if (along > -reach && along < LENGTH + reach && aside < HALF_WIDTH + reach && Math.abs(offset.y) < 2
                    && player.hurtServer(level, bear.damageSources().mobAttack(bear), DAMAGE)) {
                player.knockback(0.6, -aim.x, -aim.z);
            }
        }
    }

    private void aimAtTarget() {
        Vec3 towards = target.position().subtract(bear.position()).multiply(1, 0, 1);
        if (towards.lengthSqr() > 1.0E-4) {
            aim = towards.normalize();
        } else if (aim.lengthSqr() < 1.0E-4) {
            aim = Vec3.directionFromRotation(0, bear.getYRot());
        }
    }
}
