package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.story.StorySites;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

final class MachineFight extends ArenaFight {
    private StoryNpc shu;
    private StoryNpc mai;
    private int nextSpecial = 35;
    private int nextClaw;
    private int flee;
    private boolean rocket;
    private Vec3 direction;
    private Vec3 start;

    MachineFight(ServerLevel level, Identifier site, BlockPos middle) {
        super(level, site, middle, CharacterKind.PILAF_MACHINE, "pilaf_machine", "emperors_wish", 160);
    }

    @Override
    protected void enter() {
        shu = actor(CharacterKind.SHU, -4, -3);
        mai = actor(CharacterKind.MAI, 4, -3);
    }

    @Override
    protected void act(List<ServerPlayer> players, ServerPlayer closest) {
        if (health <= 0) {
            if (flee++ == 0) {
                removeWeakPoint();
                boss.setGlowingTag(false);
                boss.getNavigation().stop();
                boss.setInvisible(true);
                level.sendParticles(ParticleTypes.EXPLOSION, boss.getX(), boss.getY(0.5), boss.getZ(), 5, 1, 1, 1, 0.1);
                shu.getNavigation().moveTo(middle.getX() - 6, middle.getY(), middle.getZ() + 9, 0, 1.7);
                mai.getNavigation().moveTo(middle.getX() + 6, middle.getY(), middle.getZ() + 9, 0, 1.7);
            }
            if (flee >= 35) {
                succeed();
            }
            return;
        }
        if (direction == null) {
            if (ticks < nextSpecial || !rocket && boss.distanceToSqr(closest) > 3 * 3) {
                pursue(closest, 0.82);
                if (ticks >= nextClaw && boss.distanceToSqr(closest) < 2.5 * 2.5 && ticks < nextSpecial - 15) {
                    boss.play("claws");
                    attack(closest, 4);
                    nextClaw = ticks + 50;
                }
                return;
            }
            nextSpecial = ticks + (rocket ? 20 : 25);
            direction = aim(closest);
            start = boss.position();
            boss.play(rocket ? "rocket_fist" : "stomp");
        }
        face(direction);
        int elapsed = ticks - nextSpecial;
        if (elapsed <= 0) {
            warn(-elapsed);
            if (elapsed % 4 == 0) {
                if (rocket) {
                    line(start, direction, 9);
                } else {
                    circle(start, 2);
                }
            }
        }
        if (elapsed < 0) {
            return;
        }
        if (!rocket && elapsed == 0) {
            impact(players, start, 2, 5);
        }
        if (rocket) {
            if (elapsed <= 10) {
                Vec3 fist = start.add(direction.scale(0.9 * elapsed)).add(0, 1, 0);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, fist.x, fist.y, fist.z, 15, 0.3, 0.3, 0.3, 0);
                for (var player : players) {
                    if (player.position().add(0, 1, 0).distanceToSqr(fist) <= 1.15 * 1.15) {
                        attack(player, 6);
                    }
                }
            }
            if (elapsed == 10) {
                Vec3 floor = StorySites.standingSpot(level, BlockPos.containing(start.add(direction.scale(9))));
                weakPoint = new WeakPoint(level, floor.add(0, 0.55, 0), Items.IRON_BLOCK, this);
                hint(players, "fist");
            }
            if (weakPoint != null && elapsed % 5 == 0) {
                weakPoint.sparkle(level);
            }
        }
        if (elapsed >= (rocket ? 110 : 26)) {
            removeWeakPoint();
            direction = null;
            nextSpecial = ticks + 44;
            rocket = !rocket;
        }
    }
}
