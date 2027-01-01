package com.alex2k.dragonblocksuper.entity.wild;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;

/** Now and then does something of its own while nothing is going on: graze, look about, call the pack. */
final class IdleActionGoal extends Goal {
    private final WildCreature creature;
    private final String action;
    private final int rarity;
    private int left;

    IdleActionGoal(WildCreature creature, String action, int rarity) {
        this.creature = creature;
        this.action = action;
        this.rarity = reducedTickDelay(rarity);
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return creature.getTarget() == null && creature.onGround() && creature.getRandom().nextInt(rarity) == 0;
    }

    @Override
    public boolean canContinueToUse() {
        return left > 0 && creature.getTarget() == null && creature.hurtTime == 0;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        left = creature.form().actions().get(action);
        creature.getNavigation().stop();
        creature.play(action);
        if (action.equals("call")) {
            creature.playAmbientSound();
        }
    }

    @Override
    public void tick() {
        left--;
    }
}
