package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;

final class YamchaFight extends ArenaFight {
    private static final float HEALTH = 105;
    private static final float RETREAT = HEALTH / 3;
    private StoryNpc puar;
    private int flee;
    private int wolfAt = 45;
    private int punchAt;
    private Vec3 direction;

    YamchaFight(ServerLevel level, Identifier site, BlockPos middle) {
        super(level, site, middle, CharacterKind.YAMCHA, "yamcha", "desert_bandit", (int) HEALTH);
    }

    @Override
    protected void enter() {
        puar = actor(CharacterKind.PUAR, 3, -3);
        puar.play("cheer");
    }

    @Override
    protected boolean acceptHit(float damage, boolean weak) {
        return health > RETREAT && super.acceptHit(damage, weak);
    }

    @Override
    protected void act(List<ServerPlayer> players, ServerPlayer closest) {
        if (health <= RETREAT) {
            if (flee++ == 0) {
                actor(CharacterKind.BULMA, 0, 5);
                boss.setGlowingTag(false);
                puar.play("scared");
                boss.getNavigation().moveTo(middle.getX(), middle.getY(), middle.getZ() - 8, 0, 1.6);
                puar.getNavigation().moveTo(middle.getX() + 1, middle.getY(), middle.getZ() - 8, 0, 1.6);
            }
            if (flee >= 34) {
                succeed();
            }
            return;
        }

        if (direction == null) {
            if (ticks >= wolfAt && boss.distanceToSqr(closest) < 7 * 7) {
                direction = aim(closest);
                wolfAt = ticks + 25;
            } else {
                pursue(closest, 1.25);
                if (ticks >= punchAt && boss.distanceToSqr(closest) < 2 * 2) {
                    punchAt = ticks + 36;
                    boss.swing(InteractionHand.MAIN_HAND);
                    attack(closest, 4);
                }
                return;
            }
        }

        int elapsed = ticks - wolfAt;
        face(direction);
        if (elapsed <= 0) {
            warn(-elapsed);
            if (elapsed == -20) {
                boss.play("wolf_fang");
            }
            if (elapsed % 4 == 0) {
                line(boss.position(), direction, 6);
            }
        }
        if (elapsed < 0) {
            return;
        }
        if (elapsed < 8 && players.stream().noneMatch(p -> p.distanceToSqr(boss) < 1.6 * 1.6)) {
            boss.setDeltaMovement(direction.x * 0.75, boss.getDeltaMovement().y, direction.z * 0.75);
        }
        // Space the blows beyond vanilla hurt immunity. Stepping away also evades the follow-ups.
        if (elapsed == 6 || elapsed == 17 || elapsed == 28) {
            boss.swing(InteractionHand.MAIN_HAND);
            for (var player : players) {
                if (player.distanceToSqr(boss) < 2.2 * 2.2 && direction.dot(player.position().subtract(boss.position())) >= -0.4) {
                    attack(player, 2);
                }
            }
        }
        if (elapsed >= 8 && elapsed % 6 == 0) {
            level.sendParticles(ParticleTypes.CRIT, boss.getX(), boss.getY(1), boss.getZ(), 4, 0.2, 0.1, 0.2, 0);
        }
        if (elapsed >= 48) {
            direction = null;
            wolfAt = ticks + 45;
        }
    }
}
