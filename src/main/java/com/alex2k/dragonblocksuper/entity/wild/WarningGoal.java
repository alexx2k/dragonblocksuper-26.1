package com.alex2k.dragonblocksuper.entity.wild;

import com.alex2k.dragonblocksuper.ModSounds;
import java.util.EnumSet;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/** Stops, warns with sound, sparks and movement, locks its aim, acts, then stands open for a moment. */
abstract class WarningGoal extends Goal {
    /** The aim stays put for the last moments, so that stepping aside works without a dodge. */
    private static final int AIM_LOCK = 5;
    private static final DustParticleOptions ORANGE = new DustParticleOptions(0xFF7A1E, 1);

    protected final WildCreature creature;
    private final String action;
    private final int warning;
    private final int length;
    private final int cooldown;
    private final double nearest;
    private final double farthest;
    protected LivingEntity target;
    protected Vec3 aim = Vec3.ZERO;
    protected int ticks;
    private long next;

    WarningGoal(WildCreature creature, String action, int warning, int length, int cooldown, double nearest,
                double farthest) {
        this.creature = creature;
        this.action = action;
        this.warning = warning;
        this.length = length;
        this.cooldown = cooldown;
        this.nearest = nearest;
        this.farthest = farthest;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    /** @param since ticks since the warning ended, from 0 */
    protected abstract void act(ServerLevel level, int since);

    @Override
    public boolean canUse() {
        var candidate = creature.getTarget();
        if (creature.level().getGameTime() < next || !creature.onGround() || !isValid(candidate)) {
            return false;
        }
        double distance = creature.distanceTo(candidate);
        return distance >= nearest && distance <= farthest && Math.abs(candidate.getY() - creature.getY()) < 4
                && creature.getSensing().hasLineOfSight(candidate);
    }

    protected final boolean isValid(LivingEntity candidate) {
        return candidate != null && candidate.isAlive() && candidate.level() == creature.level()
                && creature.canAttack(candidate);
    }

    @Override
    public boolean canContinueToUse() {
        return ticks < warning + length && (ticks >= warning - AIM_LOCK || isValid(target));
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        target = creature.getTarget();
        ticks = 0;
        aimAtTarget();
        creature.getNavigation().stop();
        creature.play(action);
    }

    @Override
    public void stop() {
        target = null;
        next = creature.level().getGameTime() + cooldown + creature.getRandom().nextInt(41);
    }

    @Override
    public void tick() {
        if (!(creature.level() instanceof ServerLevel level)) {
            return;
        }
        if (ticks < warning) {
            if (ticks < warning - AIM_LOCK && isValid(target)) {
                aimAtTarget();
            }
            if ((warning - ticks) % 5 == 0) {
                creature.playSound(ModSounds.GADGET_WARNING.get(), 1, 0.7F + 1.1F * ticks / warning);
                level.sendParticles(ORANGE, creature.getX(), creature.getY(0.7), creature.getZ(), 8,
                        creature.getBbWidth() * 0.5, creature.getBbHeight() * 0.25, creature.getBbWidth() * 0.5, 0);
            }
        } else {
            act(level, ticks - warning);
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
        creature.setYRot(yaw);
        creature.setYBodyRot(yaw);
        creature.getLookControl().setLookAt(creature.getEyePosition().add(aim.scale(6)));
        ticks++;
    }

    private void aimAtTarget() {
        Vec3 towards = target.position().subtract(creature.position()).multiply(1, 0, 1);
        if (towards.lengthSqr() > 1.0E-4) {
            aim = towards.normalize();
        } else if (aim.lengthSqr() < 1.0E-4) {
            aim = Vec3.directionFromRotation(0, creature.getYRot());
        }
    }
}
