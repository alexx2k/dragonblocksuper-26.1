package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Only the exposed tail counts. Each pair of attacks opens it for four seconds. */
final class GreatApeFight extends ArenaFight {
    private static final int TAIL_START = 155;
    private static final int TAIL_END = TAIL_START + 80;
    private int phase;
    private int nextTarget;
    private UUID target;
    private Vec3 direction;
    private Vec3 shadow;
    private List<Vec3> rubble;
    private boolean cut;
    private StoryNpc puar;
    private int finale;

    GreatApeFight(ServerLevel level, Identifier site, BlockPos middle) {
        super(level, site, middle, CharacterKind.GREAT_APE, "great_ape", "full_moon", 0);
    }

    @Override
    protected void stage() {
        if (running) {
            super.stage();
        }
    }

    @Override
    protected void enter() {
        boss.setNoAi(true);
        level.sendParticles(ParticleTypes.POOF, boss.getX(), boss.getY(0.5), boss.getZ(), 70, 1, 2, 1, 0.1);
    }

    @Override
    protected float hitWorth() {
        return 40;
    }

    @Override
    protected boolean acceptHit(float damage, boolean weak) {
        if (!weak || weakPoint == null || cut || count() >= 3) {
            return false;
        }
        cut = true;
        setCount(count() + 1);
        return true;
    }

    @Override
    protected void act(List<ServerPlayer> players, ServerPlayer closest) {
        if (cut) {
            cut = false;
            removeWeakPoint();
            boss.play("roar");
            boss.playSound(SoundEvents.ENDER_DRAGON_GROWL, 0.7F, 0.7F);
            for (var player : players) {
                if (player.distanceToSqr(boss) < 9 * 9) {
                    player.knockback(0.45, boss.getX() - player.getX(), boss.getZ() - player.getZ());
                    player.hurtMarked = true;
                }
            }
            phase = TAIL_END;
        }
        if (count() == 3) {
            finishCut();
            return;
        }
        if (phase == 0 || phase == 85) {
            ServerPlayer chosen = players.get(nextTarget++ % players.size());
            target = chosen.getUUID();
            direction = aim(chosen);
        }
        if (phase <= 60) {
            // Track the player for two seconds, then let them walk out of the marked area.
            if (phase < 40) {
                ServerPlayer chosen = players.stream().filter(p -> target.equals(p.getUUID())).findFirst().orElse(closest);
                shadow = chosen.position();
            }
            if (phase == 33) {
                boss.play("stomp");
            }
            warn(60 - phase);
            if (phase % 4 == 0) {
                circle(shadow, 2);
            }
            if (phase == 60) {
                impact(players, shadow, 2, 6);
            }
        } else if (phase == 85) {
            boss.play("throw");
        } else if (phase >= 100 && phase <= 130) {
            if (phase == 100) {
                Vec3 center = players.stream().filter(p -> target.equals(p.getUUID())).findFirst().orElse(closest).position();
                Vec3 side = new Vec3(-direction.z, 0, direction.x).scale(3.5);
                rubble = List.of(center, center.add(side), center.subtract(side));
            }
            warn(130 - phase);
            if (phase % 5 == 0) {
                rubble.forEach(spot -> circle(spot, 1.5));
            }
            if (phase == 130) {
                rubble.forEach(spot -> impact(players, spot, 1.5, 4));
            }
        } else if (phase == 137) {
            boss.play("off_balance");
        } else if (phase == TAIL_START) {
            // The supplied tail curls to the ape's left, roughly three blocks behind its feet.
            Vec3 center = boss.position().subtract(direction.scale(3.1)).add(direction.z * 0.6, 1.35, -direction.x * 0.6);
            weakPoint = new WeakPoint(level, center, Items.BROWN_WOOL, this);
            hint(players, "tail");
        } else if (phase == TAIL_END) {
            removeWeakPoint();
        }
        if (weakPoint != null && phase % 4 == 0) {
            weakPoint.sparkle(level);
        }
        face(direction);
        if (++phase >= TAIL_END + 66) {
            phase = 0;
        }
    }

    private void finishCut() {
        if (finale == 0) {
            Vec3 behind = direction.scale(-3);
            int x = (int) Math.round(behind.x);
            int z = (int) Math.round(behind.z);
            actor(CharacterKind.YAMCHA, x, z).getLookControl().setLookAt(boss);
            puar = actor(CharacterKind.PUAR, x + 1, z);
            puar.setForm("puar_scissors");
        } else if (finale == 18) {
            puar.play("snip");
        } else if (finale == 45) {
            boss.setInvisible(true);
            level.sendParticles(ParticleTypes.POOF, boss.getX(), boss.getY(0.5), boss.getZ(), 70, 1, 2, 1, 0.1);
        } else if (finale == 55) {
            succeed();
        }
        finale++;
    }
}
