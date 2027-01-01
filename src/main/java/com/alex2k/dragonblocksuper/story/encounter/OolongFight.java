package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/** Three fifteen-second disguises. The bull charge uses the supplied demon body until a bull form exists. */
final class OolongFight extends ArenaFight {
    private static final int PHASE = 15 * 20;
    private int attackAt;
    private Vec3 direction;

    OolongFight(ServerLevel level, Identifier site, BlockPos middle) {
        super(level, site, middle, CharacterKind.OOLONG, "oolong", "oolong", 0);
    }

    @Override
    protected void enter() {
        boss.setForm("oolong_demon");
    }

    @Override
    protected boolean acceptHit(float damage, boolean weak) {
        return true; // Flinch only. The bar is a timer.
    }

    @Override
    protected void act(List<ServerPlayer> players, ServerPlayer closest) {
        showBar(players, 1F - ticks / (3F * PHASE));
        if (ticks >= 3 * PHASE) {
            if (ticks == 3 * PHASE) {
                boss.getNavigation().stop();
                boss.setGlowingTag(false);
                boss.setForm("oolong_pig");
            }
            if (ticks >= 3 * PHASE + 15) {
                succeed();
            }
            return;
        }
        int phase = ticks / PHASE;
        if (ticks % PHASE == 0) {
            level.sendParticles(ParticleTypes.POOF, boss.getX(), boss.getY(0.5), boss.getZ(), 32, 0.65, 0.8, 0.65, 0.1);
            boss.setGlowingTag(false);
            attackAt = ticks + 30;
            direction = null;
        }
        boolean charge = phase == 1;
        if (direction == null) {
            if (ticks < attackAt) {
                return;
            }
            if (boss.distanceToSqr(closest) > (charge ? 100 : 9)) {
                pursue(closest, phase == 0 ? 0.8 : 1.2);
                return;
            }
            attackAt = ticks + 24;
            direction = aim(closest);
        }

        int elapsed = ticks - attackAt;
        face(direction);
        if (elapsed <= 0) {
            warn(-elapsed);
            if (!charge && elapsed == -16) {
                boss.play("swipe");
            }
            if (elapsed % 4 == 0) {
                if (charge) {
                    line(boss.position(), direction, 10);
                } else {
                    circle(boss.position(), 3.2);
                }
            }
        }
        if (elapsed < 0) {
            return;
        }
        if (!charge) {
            boss.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, 0.65F);
            for (var player : players) {
                Vec3 offset = player.position().subtract(boss.position());
                if (offset.horizontalDistanceSqr() <= 3.2 * 3.2 && Math.abs(offset.y) <= 2 && direction.dot(offset) >= -0.3) {
                    attack(player, 2);
                }
            }
            direction = null;
            attackAt = ticks + (phase == 0 ? 40 : 25);
        } else {
            boolean stop = elapsed >= 14 || elapsed > 0 && boss.horizontalCollision;
            for (var player : players) {
                if (boss.distanceToSqr(player) <= 1.5 * 1.5) {
                    attack(player, 3);
                    stop = true;
                }
            }
            if (stop) {
                direction = null;
                attackAt = ticks + 40;
                boss.setDeltaMovement(0, boss.getDeltaMovement().y, 0);
                level.sendParticles(ParticleTypes.CRIT, boss.getX(), boss.getY(1), boss.getZ(), 12, 0.4, 0.1, 0.4, 0.1);
            } else {
                boss.setDeltaMovement(direction.x * 0.72, boss.getDeltaMovement().y, direction.z * 0.72);
            }
        }
    }
}
