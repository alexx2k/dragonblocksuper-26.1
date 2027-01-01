package com.alex2k.dragonblocksuper.entity;

import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.entity.ki.KiProjectileEntity;
import com.alex2k.dragonblocksuper.technique.projectile.KiProjectileTechnique;
import com.alex2k.dragonblocksuper.technique.projectile.impact.KiImpactType;
import java.util.EnumSet;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

final class SaibamanKiBlastGoal extends Goal {
    private static final double MIN_RANGE_SQUARED = 4.0 * 4.0;
    private static final double MAX_RANGE_SQUARED = 12.0 * 12.0;
    private static final int CHARGE_TICKS = 18;
    private static final KiProjectileTechnique BLAST =
            new KiProjectileTechnique(0, 100, 2.0F, 0.55, 30, 0xA9E44A, 0.0F, KiImpactType.DISSIPATE);
    private static final DustParticleOptions CHARGE_PARTICLE = new DustParticleOptions(BLAST.colour(), 0.9F);

    private final SaibamanEntity saibaman;
    private LivingEntity chargingTarget;
    private int ticksToFire;
    private long nextChargeTick;

    SaibamanKiBlastGoal(SaibamanEntity saibaman) {
        this.saibaman = saibaman;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return saibaman.level().getGameTime() >= nextChargeTick && canChargeAt(saibaman.getTarget());
    }

    @Override
    public boolean canContinueToUse() {
        return ticksToFire > 0 && saibaman.getTarget() == chargingTarget && canChargeAt(chargingTarget);
    }

    private boolean canChargeAt(LivingEntity target) {
        if (target == null || !target.isAlive() || saibaman.hurtTime > 0 || !saibaman.canAttack(target)) {
            return false;
        }
        double distanceSquared = saibaman.distanceToSqr(target);
        return distanceSquared >= MIN_RANGE_SQUARED && distanceSquared <= MAX_RANGE_SQUARED
                && saibaman.getSensing().hasLineOfSight(target);
    }

    @Override
    public void start() {
        chargingTarget = saibaman.getTarget();
        ticksToFire = CHARGE_TICKS + saibaman.getRandom().nextInt(7);
        saibaman.getNavigation().stop();
        saibaman.playSound(ModSounds.KI_CHARGE_START.get(), 0.8F, 1.2F);
    }

    @Override
    public void stop() {
        chargingTarget = null;
        ticksToFire = 0;
        nextChargeTick = saibaman.level().getGameTime() + BLAST.cooldownTicks()
                + saibaman.getRandom().nextInt(41);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (!(saibaman.level() instanceof ServerLevel level) || !canContinueToUse()) {
            ticksToFire = 0;
            return;
        }

        LivingEntity target = chargingTarget;
        saibaman.getLookControl().setLookAt(target);
        Vec3 origin = saibaman.getEyePosition();
        if (--ticksToFire == 0) {
            Vec3 direction = target.position().add(0, target.getBbHeight() * 0.6, 0).subtract(origin);
            KiProjectileEntity projectile = new KiProjectileEntity(level, saibaman, direction, BLAST);
            projectile.setPos(origin);
            if (level.addFreshEntity(projectile)) {
                saibaman.playSound(ModSounds.KI_BLAST.get(), 0.8F, 1.15F);
            }
        } else if (ticksToFire % 3 == 0) {
            level.sendParticles(CHARGE_PARTICLE, origin.x, origin.y + 0.15, origin.z,
                    4, 0.17, 0.1, 0.17, 0.01);
        }
    }
}
