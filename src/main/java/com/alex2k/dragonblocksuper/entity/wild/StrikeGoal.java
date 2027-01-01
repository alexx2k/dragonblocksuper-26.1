package com.alex2k.dragonblocksuper.entity.wild;

import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.player.guard.Guard;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/** A bite, pounce, charge or smash along the line it warned about. */
final class StrikeGoal extends WarningGoal {
    private static final double KNOCKBACK = 0.8;

    private final WildCreature.Strike strike;
    private final Set<Entity> struck = new HashSet<>();
    private boolean thrownBack;

    StrikeGoal(WildCreature creature, WildCreature.Strike strike) {
        super(creature, strike.action(), strike.warning(), strike.length() + strike.rest(), strike.cooldown(),
                strike.nearest(), strike.farthest());
        this.strike = strike;
    }

    @Override
    public void start() {
        super.start();
        struck.clear();
        thrownBack = false;
    }

    @Override
    protected void act(ServerLevel level, int since) {
        if (since >= strike.length() || thrownBack) {
            return;
        }
        var movement = creature.getDeltaMovement();
        if (since == 0) {
            creature.playSound(creature.species() == WildCreature.Species.RAPTOR
                    ? ModSounds.CREATURE_RAPTOR_ATTACK.get() : SoundEvents.PLAYER_ATTACK_SWEEP, 1, 0.7F);
            if (strike.leap() > 0) {
                movement = movement.add(0, strike.leap(), 0);
            }
        }
        creature.setDeltaMovement(aim.x * strike.dash(), movement.y, aim.z * strike.dash());
        double width = strike.width();
        // The head goes first, so it reaches further ahead than to the sides.
        var reach = creature.getBoundingBox().expandTowards(aim.scale(strike.dash() + 0.4 + width)).inflate(width * 0.4, 0, width * 0.4);
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, reach,
                other -> (other == target || other instanceof Player) && isValid(other))) {
            // One chance each. A dodge or a shield uses it up.
            if (struck.add(other)) {
                hit(level, other);
            }
        }
    }

    private void hit(ServerLevel level, LivingEntity other) {
        float damage = (float) creature.getAttributeValue(Attributes.ATTACK_DAMAGE) + strike.bonus();
        if (other.hurtServer(level, creature.damageSources().mobAttack(creature), damage)) {
            other.knockback(KNOCKBACK, -aim.x, -aim.z);
            creature.setLastHurtMob(other);
            creature.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, 0.8F);
        } else if (Guard.blockedPerfectlyNow(other)) {
            thrownBack = true;
        }
    }
}
