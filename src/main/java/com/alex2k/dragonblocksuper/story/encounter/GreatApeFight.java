package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.entity.character.CharacterEntity;
import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.story.StorySites;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Only the exposed tail counts. Each pair of attacks opens it for four seconds. */
final class GreatApeFight extends ArenaFight {
    private static final int TAIL_START = 155;
    private static final int TAIL_END = TAIL_START + 80;
    /** The last scene, in ticks. The blades shut 21 ticks into "cut", the tail drops 39 into the ape's "tail_cut". */
    private static final int PUAR_CHANGES = 6;
    private static final int SNIP_START = 18;
    private static final int CUT = SNIP_START + 21;
    private static final int GOKU_BACK = 64;
    /** Large enough for the open blades to fit round the tail, and how far off the ground that puts Puar. */
    private static final double SCISSORS_SIZE = 2.2;
    private static final double PUAR_HEIGHT = -0.41;
    private int phase;
    private int nextTarget;
    private UUID target;
    private Vec3 direction;
    private Vec3 shadow;
    private List<Vec3> rubble;
    private boolean cut;
    private StoryNpc puar;
    private Vec3 puarFrom;
    private StoryNpc goku;
    private StoryNpc bulma;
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
            if (count() < 3) {
                boss.play("roar");
                boss.playSound(SoundEvents.ENDER_DRAGON_GROWL, 0.7F, 0.7F);
            }
            for (var player : players) {
                if (player.distanceToSqr(boss) < 9 * 9) {
                    player.knockback(0.45, boss.getX() - player.getX(), boss.getZ() - player.getZ());
                    player.hurtMarked = true;
                }
            }
            phase = TAIL_END;
        }
        if (count() == 3) {
            finishCut(closest);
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

    /** A place beside the ape, in blocks to its left and in front of it. */
    private Vec3 beside(double left, double ahead) {
        return boss.position().add(direction.scale(ahead)).add(direction.z * left, 0, -direction.x * left);
    }

    private StoryNpc helper(CharacterKind kind, double left, double ahead) {
        Vec3 spot = beside(left, ahead).subtract(middle.getBottomCenter());
        return actor(kind, (int) Math.round(spot.x), (int) Math.round(spot.z));
    }

    private void finishCut(ServerPlayer closest) {
        if (finale == 0) {
            boss.play("tail_cut");
            // On the ape's right. The tail reaches almost five blocks back and curls to its left.
            helper(CharacterKind.YAMCHA, -3.2, -5).getLookControl().setLookAt(boss);
            puar = helper(CharacterKind.PUAR, -2.4, -3.6);
            puar.setNoAi(true);
            puarFrom = puar.position();
            // Square to the tail at the cut, with the face toward whoever stands behind the ape.
            Vec3 away = direction.scale(-0.91).add(direction.z * 0.41, 0, -direction.x * 0.41);
            float yaw = (float) Math.toDegrees(Math.atan2(-away.x, away.z));
            face(puar, yaw);
        } else if (finale == PUAR_CHANGES) {
            puar.setForm("puar_scissors");
        } else if (finale == PUAR_CHANGES + CharacterEntity.PUFF_TICK) {
            puar.getAttribute(Attributes.SCALE).setBaseValue(SCISSORS_SIZE);
        } else if (finale == SNIP_START) {
            puar.play("cut");
        } else if (finale == CUT) {
            boss.playSound(SoundEvents.SHEEP_SHEAR, 1.5F, 0.8F);
            boss.playSound(SoundEvents.ENDER_DRAGON_GROWL, 0.7F, 0.7F);
            Vec3 at = beside(0.33, -2.58);
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y + 1.25, at.z, 14, 0.2, 0.2, 0.2, 0.2);
        } else if (finale == GOKU_BACK) {
            boss.setInvisible(true);
            level.sendParticles(ParticleTypes.POOF, boss.getX(), boss.getY(0.5), boss.getZ(), 70, 1, 2, 1, 0.1);
            if (site.equals(StorySites.CASTLE)) {
                goku = actor(CharacterKind.CHILD_GOKU, 0, 0);
                goku.setForm("child_goku_no_tail");
                turnTo(goku, closest);
                bulma = actor(CharacterKind.BULMA, 2, 1);
                turnTo(bulma, closest);
            }
        } else if (finale == GOKU_BACK + 12) {
            succeed();
        }
        if (finale > PUAR_CHANGES && finale < GOKU_BACK) {
            // Up beside the tail, then the open blades slide round it. Back again before they turn upright.
            Vec3 ready = beside(-1.29, -3.31).add(0, PUAR_HEIGHT, 0);
            Vec3 around = beside(-0.33, -2.88).add(0, PUAR_HEIGHT, 0);
            Vec3 spot = puarFrom.lerp(ready, ease((finale - PUAR_CHANGES) / (double) (SNIP_START - PUAR_CHANGES)))
                    .add(around.subtract(ready).scale(ease((finale - SNIP_START - 8) / 6.0)
                            - ease((finale - CUT - 6) / 8.0)));
            puar.setPos(spot);
        }
        finale++;
    }

    private static double ease(double t) {
        double x = Math.clamp(t, 0.0, 1.0);
        return x * x * (3 - 2 * x);
    }

    private static void turnTo(StoryNpc npc, ServerPlayer player) {
        Vec3 way = player.position().subtract(npc.position());
        face(npc, (float) Math.toDegrees(Math.atan2(-way.x, way.z)));
    }

    private static void face(StoryNpc npc, float yaw) {
        npc.setYRot(yaw);
        npc.setYBodyRot(yaw);
        npc.setYHeadRot(yaw);
    }

    @Override
    protected void begin() {
        if (site.equals(StorySites.CASTLE)) {
            // In a rematch, or when a friend is still on this step, he is the ape once more.
            StorySites.setEmpty(StorySites.YARD, true);
        }
    }

    @Override
    protected void left() {
        if (!site.equals(StorySites.CASTLE)) {
            return;
        }
        StorySites.setEmpty(StorySites.YARD, false);
        if (succeeded && goku != null) {
            // The ones who stay take over on the spot.
            StorySites.arrive(level, StorySites.YARD);
            StorySites.resident(StorySites.YARD, StoryNpc.GOKU).ifPresent(npc -> face(npc, goku.getYRot()));
            StorySites.resident(StorySites.YARD, StoryNpc.BULMA).ifPresent(npc -> face(npc, bulma.getYRot()));
        }
    }
}
