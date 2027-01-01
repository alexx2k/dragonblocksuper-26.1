package com.alex2k.dragonblocksuper.entity.wild;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;

/** Attacks on sight. Being an {@link Enemy} also makes fighting it count as training. */
public final class WildEnemy extends WildCreature implements Enemy {
    public WildEnemy(EntityType<? extends WildCreature> type, Level level, Species species) {
        super(type, level, species);
    }
}
