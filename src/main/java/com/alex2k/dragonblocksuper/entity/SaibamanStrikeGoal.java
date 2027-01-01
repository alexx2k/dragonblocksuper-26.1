package com.alex2k.dragonblocksuper.entity;

import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.player.guard.Guard;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * A strong hit with a clear warning: stop and glow, lock the aim, lunge, then stand open for a moment. Damage does not
 * interrupt it. The aim lock and the pause afterwards leave a way out for players who cannot dodge.
 */
final class SaibamanStrikeGoal extends Goal {
    // Placeholders until balancing.
    private static final double START_RANGE_SQUARED = 3.0 * 3.0;
    private static final int AIM_LOCK_TICK = SaibamanEntity.WIND_UP_TICKS - 5;
    private static final int LUNGE_TICKS = 5;
    private static final double LUNGE_SPEED = 0.5;
    private static final int RECOVERY_TICKS = 20;
    private static final int COOLDOWN_TICKS = 120;
    private static final float BONUS_DAMAGE = 4.0F;
    private static final double KNOCKBACK = 0.8;
    // Orange, unlike the green of its Ki blast.
    private static final DustParticleOptions WARNING_PARTICLE = new DustParticleOptions(0xFF7A1E, 0.9F);

    private final SaibamanEntity saibaman;
    private final Set<Entity> struck = new HashSet<>();
    private LivingEntity target;
    private Vec3 aim = Vec3.ZERO;
    private int ticks;
    private long nextStrikeTick;

    SaibamanStrikeGoal(SaibamanEntity saibaman) {
        this.saibaman = saibaman;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity candidate = saibaman.getTarget();
        return saibaman.level().getGameTime() >= nextStrikeTick && saibaman.onGround() && isValid(candidate)
                && saibaman.distanceToSqr(candidate) <= START_RANGE_SQUARED
                && saibaman.getSensing().hasLineOfSight(candidate);
    }

    private boolean isValid(LivingEntity candidate) {
        return candidate != null && candidate.isAlive() && candidate.level() == saibaman.level()
                && saibaman.canAttack(candidate);
    }

    @Override
    public boolean canContinueToUse() {
        // Once the aim is locked it follows through, wherever the target went.
        return ticks < SaibamanEntity.WIND_UP_TICKS + LUNGE_TICKS + RECOVERY_TICKS
                && (ticks >= AIM_LOCK_TICK || isValid(target));
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        target = saibaman.getTarget();
        ticks = 0;
        struck.clear();
        aimAtTarget();
        saibaman.getNavigation().stop();
        saibaman.setWindingUp(true);
    }

    @Override
    public void stop() {
        saibaman.setWindingUp(false);
        target = null;
        struck.clear();
        nextStrikeTick = saibaman.level().getGameTime() + COOLDOWN_TICKS + saibaman.getRandom().nextInt(41);
    }

    @Override
    public void tick() {
        if (!(saibaman.level() instanceof ServerLevel level) || !canContinueToUse()) {
            return;
        }
        if (ticks < SaibamanEntity.WIND_UP_TICKS) {
            windUp(level);
        } else if (ticks < SaibamanEntity.WIND_UP_TICKS + LUNGE_TICKS) {
            lunge(level);
        }
        faceAim();
        ticks++;
    }

    private void windUp(ServerLevel level) {
        if (ticks < AIM_LOCK_TICK) {
            aimAtTarget();
        }
        if (ticks % 5 == 0) {
            // Rises as the hit nears. The last, highest note marks the aim lock.
            saibaman.playSound(ModSounds.GADGET_WARNING.get(), 1.0F, 0.7F + ticks * 0.06F);
        }
        if (ticks % 2 == 0) {
            level.sendParticles(WARNING_PARTICLE, saibaman.getX(), saibaman.getY(0.6), saibaman.getZ(),
                    2 + ticks / 5, 0.3, 0.35, 0.3, 0.01);
        }
    }

    private void lunge(ServerLevel level) {
        if (ticks == SaibamanEntity.WIND_UP_TICKS) {
            saibaman.setWindingUp(false);
            saibaman.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.6F);
        }
        saibaman.setDeltaMovement(aim.x * LUNGE_SPEED, saibaman.getDeltaMovement().y, aim.z * LUNGE_SPEED);
        var reach = saibaman.getBoundingBox().expandTowards(aim.scale(LUNGE_SPEED + 0.4)).inflate(0.15, 0, 0.15);
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, reach,
                other -> (other == target || other instanceof Player) && isValid(other))) {
            // One chance each. A dodge or a shield uses it up.
            if (struck.add(other)) {
                strike(level, other);
            }
        }
    }

    private void strike(ServerLevel level, LivingEntity other) {
        float damage = (float) saibaman.getAttributeValue(Attributes.ATTACK_DAMAGE) + BONUS_DAMAGE;
        if (other.hurtServer(level, saibaman.damageSources().mobAttack(saibaman), damage)) {
            other.knockback(KNOCKBACK, -aim.x, -aim.z);
            saibaman.setLastHurtMob(other);
            saibaman.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0F, 0.8F);
        } else if (Guard.blockedPerfectlyNow(other)) {
            // Thrown back: skip the rest of the lunge, so it does not push through.
            ticks = SaibamanEntity.WIND_UP_TICKS + LUNGE_TICKS;
        }
    }

    private void aimAtTarget() {
        Vec3 towards = target.position().subtract(saibaman.position()).multiply(1, 0, 1);
        if (towards.lengthSqr() > 1.0E-4) {
            aim = towards.normalize();
        } else if (aim.lengthSqr() < 1.0E-4) {
            aim = Vec3.directionFromRotation(0, saibaman.getYRot());
        }
    }

    private void faceAim() {
        float yaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
        saibaman.setYRot(yaw);
        saibaman.setYBodyRot(yaw);
        saibaman.getLookControl().setLookAt(saibaman.getEyePosition().add(aim.scale(3)));
    }
}
