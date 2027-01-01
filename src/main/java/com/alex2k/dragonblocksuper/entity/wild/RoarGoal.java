package com.alex2k.dragonblocksuper.entity.wild;

import com.alex2k.dragonblocksuper.ModSounds;
import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;

/** Announces a hunt, which gives whoever it saw a moment to run or get ready. */
final class RoarGoal extends Goal {
    private static final int LENGTH = 50;
    private static final int SOUND_AT = 13;
    private static final int COOLDOWN = 600;

    private final WildCreature creature;
    private int ticks;
    private long next;

    RoarGoal(WildCreature creature) {
        this.creature = creature;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return creature.getTarget() != null && creature.level().getGameTime() >= next && creature.onGround();
    }

    @Override
    public boolean canContinueToUse() {
        return ticks < LENGTH;
    }

    @Override
    public boolean isInterruptable() {
        return false;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        ticks = 0;
        next = creature.level().getGameTime() + COOLDOWN;
        creature.getNavigation().stop();
        creature.play("roar");
    }

    @Override
    public void tick() {
        if (creature.getTarget() != null) {
            creature.getLookControl().setLookAt(creature.getTarget());
        }
        if (++ticks == SOUND_AT) {
            creature.playSound(ModSounds.CREATURE_TYRANNOSAUR_ROAR.get(), 2.5F, 1);
        }
    }
}
