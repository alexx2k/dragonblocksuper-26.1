package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.entity.ki.KiWaveEntity;
import com.alex2k.dragonblocksuper.move.Moves;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.story.StorySites;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What the player does between the scenes of Chapter 2. None of it can beat them, and nothing of the world is changed. */
final class ChapterTwoTasks {
    private static final DustParticleOptions RED = new DustParticleOptions(0xFF3024, 1.1F);
    private static final DustParticleOptions ORANGE = new DustParticleOptions(0xFF7A1E, 1.2F);

    private ChapterTwoTasks() {
    }

    static void register() {
        add("launch_rescue", 0, OfficerFight::new);
        add("launch_sneeze", Corks.SHOTS, Corks::new);
        add("stone_search", 0, StoneSearch::new);
        add("stone_chase", 3, (level, site, middle) ->
                new OolongChase(level, site, middle, CharacterKind.KID_KRILLIN, "stone_chase", "ch2/marked_stone", "stone_chase", "give_up"));
        add("island_milk", MilkRound.STOPS, MilkRound::new);
        add("island_ploughing", Ploughing.TILES, Ploughing::new);
        add("bees", Bees.SWOOPS, Bees::new);
        add("shark_swim", SharkSwim.BUOYS.length, SharkSwim::new);
        add("training_months", 4, TrainingMonths::new);
        add("boulder", 0, BoulderPush::new);
        add("high_jump", HighJumps.JUMPS, HighJumps::new);
        add("protect_crowd", CrowdShield.STONES, CrowdShield::new);
        add("kamehameha_lesson", 3, WaveLesson::new);
    }

    private static void add(String name, int goal, Encounters.Factory factory) {
        Encounters.register(ChapterFights.id(name), new Encounters.Type(goal, factory));
    }

    private static double flat(Vec3 one, Vec3 other) {
        return one.subtract(other).horizontalDistance();
    }

    /** One officer for the player, one for Goku. They give up, and nobody is really hurt. */
    private static final class OfficerFight extends ArenaFight {
        private static final int SNEEZE = 25;
        private final Subtitles subtitles = new Subtitles("launch_rescue");
        private StoryNpc second;
        private StoryNpc launch;
        private StoryNpc goku;
        private int over;

        OfficerFight(ServerLevel level, Identifier site, BlockPos middle) {
            super(level, site, middle, CharacterKind.OFFICER, "launch_rescue", "ch2/new_student", 50);
        }

        @Override
        protected void enter() {
            launch = actor(CharacterKind.LAUNCH, 0, -4);
            launch.setForm("launch_blonde");
            second = actor(CharacterKind.OFFICER, 4, -1);
            goku = actor(CharacterKind.CHILD_GOKU, 4, -3);
            goku.setForm("child_goku_no_tail");
        }

        @Override
        protected void act(List<ServerPlayer> players, ServerPlayer closest) {
            subtitles.tick(players);
            if (ticks == 2) {
                launch.play("sneeze");
            }
            if (ticks == SNEEZE) {
                launch.setForm("launch_blue");
                launch.playSound(SoundEvents.PANDA_SNEEZE, 1, 1.2F);
                subtitles.say(1);
            }
            if (health <= 0) {
                if (over++ == 0) {
                    boss.getNavigation().stop();
                    boss.setGlowingTag(false);
                    boss.play("give_up");
                    second.play("give_up");
                    subtitles.say(2);
                }
                if (over == 50) {
                    for (var officer : List.of(boss, second)) {
                        officer.getNavigation().moveTo(middle.getX() - 14, middle.getY(), middle.getZ() + 6, 1.5);
                    }
                }
                if (over >= 95) {
                    succeed();
                }
                return;
            }
            // Goku keeps the other one busy.
            second.getLookControl().setLookAt(goku);
            goku.getLookControl().setLookAt(second);
            if (ticks % 24 == 4) {
                goku.swing(InteractionHand.MAIN_HAND);
                second.playSound(SoundEvents.PLAYER_ATTACK_WEAK, 0.5F, 1.2F);
            } else if (ticks % 24 == 16) {
                second.swing(InteractionHand.MAIN_HAND);
            }
            if (ticks < 50) {
                return;
            }
            pursue(closest, 1.2);
            if (ticks % 30 == 18 && boss.distanceToSqr(closest) < 2.3 * 2.3) {
                boss.swing(InteractionHand.MAIN_HAND);
            }
            if (ticks % 30 == 21 && boss.distanceToSqr(closest) < 2.3 * 2.3) {
                attack(closest, 3);
            }
        }
    }

    /** The blonde Launch has a cork gun. Each shot is aimed a moment before it comes. */
    private static final class Corks extends Staged {
        static final int SHOTS = 10;
        private static final int GAP = 34;
        private static final int READY = 70;
        private static final int AIMED = 12;
        private static final int FIRED = 24;
        private static final double REACH = 18;
        private StoryNpc launch;
        private Vec3 way = Vec3.ZERO;
        private int over;

        Corks(ServerLevel level, Identifier site, BlockPos middle) {
            super(level, site, middle, "launch_sneeze");
        }

        @Override
        protected void begin() {
            launch = actor(CharacterKind.LAUNCH, "launch_blue", ground(3, 4), spot(3, 0, 10));
            launch.play("sneeze");
        }

        @Override
        protected void fight(List<ServerPlayer> players) {
            if (lostAnActor()) {
                end(false);
                begin();
                ticks = 0;
            }
            advance();
            subtitles.tick(players);
            if (ticks == 22) {
                launch.setForm("launch_blonde");
                launch.playSound(SoundEvents.PANDA_SNEEZE, 1, 1.2F);
                subtitles.say(1);
            }
            if (ticks == 50) {
                subtitles.say(2);
            }
            if (over > 0) {
                if (++over == 24) {
                    launch.setForm("launch_blue");
                    launch.playSound(SoundEvents.PANDA_SNEEZE, 1, 1.2F);
                }
                if (over > 60) {
                    succeed();
                }
                return;
            }
            if (ticks < READY) {
                return;
            }
            int now = (ticks - READY) % GAP;
            ServerPlayer target = players.get((ticks - READY) / GAP % players.size());
            if (now == 0 && (ticks - READY) / GAP % 2 == 0) {
                launch.play("shoot");
            }
            if (now <= AIMED) {
                Vec3 line = target.position().subtract(launch.position()).multiply(1, 0, 1);
                way = line.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : line.normalize();
                face(launch, launch.position().add(way));
            }
            Vec3 muzzle = launch.position().add(way.scale(0.9));
            if (now < FIRED && now % 3 == 0) {
                for (double at = 0; at < REACH; at += 0.7) {
                    level.sendParticles(RED, muzzle.x + way.x * at, muzzle.y + 0.15, muzzle.z + way.z * at, 1, 0.03, 0.02, 0.03, 0);
                }
            }
            if (now != FIRED) {
                return;
            }
            launch.playSound(SoundEvents.FIREWORK_ROCKET_BLAST, 1, 1.7F);
            for (double at = 0; at < REACH; at += 0.8) {
                level.sendParticles(ParticleTypes.WHITE_SMOKE, muzzle.x + way.x * at, muzzle.y + 1.1, muzzle.z + way.z * at, 1, 0.02, 0.02, 0.02, 0);
            }
            for (var player : players) {
                Vec3 to = player.position().subtract(muzzle).multiply(1, 0, 1);
                double along = to.dot(way);
                if (along > 0 && along < REACH && to.subtract(way.scale(along)).length() < 0.65
                        && sting(player, level.damageSources().mobAttack(launch), 1.5F)) {
                    player.knockback(0.4, -way.x, -way.z);
                }
            }
            setCount(count() + 1);
            if (count() >= SHOTS) {
                over = 1;
                launch.play("sneeze");
                subtitles.say(3);
            }
        }
    }

    /** Warmer, colder: the stone lies somewhere in the jungle, and only its glint gives it away. */
    private static final class StoneSearch extends Staged {
        private static final int FAR = 17;
        private static final int NEAR = 7;
        private static final int HELP_AFTER = 75 * 20;
        private StoryNpc stone;
        private StoryNpc goku;
        private StoryNpc krillin;

        StoneSearch(ServerLevel level, Identifier site, BlockPos middle) {
            super(level, site, middle, "stone_search");
        }

        @Override
        protected void begin() {
            ticks = 0;
            stone = actor(CharacterKind.MARKED_STONE, null, hidingPlace(), spot(0, 0, 0));
            goku = actor(CharacterKind.CHILD_GOKU, "child_goku_training", ground(4, 2), spot(8, 0, -4));
            krillin = actor(CharacterKind.KID_KRILLIN, "kid_krillin_gi", ground(-4, 2), spot(-8, 0, -4));
            goku.setNoAi(false);
            krillin.setNoAi(false);
        }

        private Vec3 hidingPlace() {
            for (int i = 0; i < 60; i++) {
                float angle = level.getRandom().nextFloat() * Mth.PI;
                float distance = Mth.lerp(level.getRandom().nextFloat(), NEAR, FAR - i / 8F);
                int x = middle.getX() + Math.round(Mth.cos(angle) * distance);
                int z = middle.getZ() - Math.round(Mth.sin(angle) * distance);
                // Under the trees, so the sky does not help.
                Vec3 spot = StorySites.standingSpot(level, new BlockPos(x, middle.getY(), z));
                if (Math.abs(spot.y - middle.getY()) <= 1 && level.noCollision(
                        EntityType.PLAYER.getDimensions().makeBoundingBox(spot))) {
                    return spot;
                }
            }
            return ground(5, -4);
        }

        @Override
        protected void fight(List<ServerPlayer> players) {
            if (lostAnActor()) {
                end(false);
                begin();
            }
            advance();
            if (ticks % 50 == 1) {
                for (var friend : List.of(goku, krillin)) {
                    Vec3 to = ground(level.getRandom().nextInt(21) - 10, 2 - level.getRandom().nextInt(13));
                    friend.getNavigation().moveTo(to.x, to.y, to.z, 1.3);
                }
            }
            if (ticks % 30 == 0) {
                level.sendParticles(ParticleTypes.END_ROD, stone.getX(), stone.getY() + 0.3, stone.getZ(), 2, 0.1, 0.1, 0.1, 0.01);
            }
            for (var player : players) {
                double away = player.position().distanceTo(stone.position());
                if (away < 1.5) {
                    stone.playSound(SoundEvents.ITEM_PICKUP, 1, 0.8F);
                    succeed();
                    return;
                }
                if (ticks % 10 == 0) {
                    String heat = away < 4 ? "burning" : away < 8 ? "hot" : away < 13 ? "warm" : "cold";
                    player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.stone." + heat)
                            .append(ticks > HELP_AFTER ? "  " + arrowTo(player, stone.position()) : ""));
                }
            }
        }
    }

    /** Tied to a tree by a short rope. The bees come in straight lines, each shown beforehand. */
    private static final class Bees extends Staged {
        static final int SWOOPS = 12;
        private static final double ROPE = 4.5;
        private static final int AIMED = 12;
        private static final int START = 22;
        private static final int LENGTH = 12;
        private static final int GAP = 40;
        private Bee bee;
        private Vec3 from;
        private Vec3 to;
        private boolean stung;

        Bees(ServerLevel level, Identifier site, BlockPos middle) {
            super(level, site, middle, "bees");
        }

        private Bee bee(Vec3 at) {
            var made = new Bee(EntityType.BEE, level) {
                @Override
                public boolean hurtServer(ServerLevel world, DamageSource source, float damage) {
                    return false;
                }

                @Override
                public InteractionResult mobInteract(Player player, InteractionHand hand) {
                    return InteractionResult.PASS;
                }

                @Override
                public boolean shouldBeSaved() {
                    return false;
                }
            };
            made.setNoAi(true);
            made.setNoGravity(true);
            made.snapTo(at, 0, 0);
            level.addFreshEntity(made);
            return made;
        }

        @Override
        protected void fight(List<ServerPlayer> players) {
            advance();
            Vec3 knot = spot(-0.5, 1.4, -3);
            for (var player : players) {
                Vec3 out = player.position().subtract(spot(0, 0, 0)).multiply(1, 0, 1);
                if (out.length() > ROPE && out.length() < ROPE + 12) {
                    Vec3 back = out.normalize().scale(-0.35);
                    player.setDeltaMovement(back.x, player.getDeltaMovement().y, back.z);
                    player.hurtMarked = true;
                }
                if (ticks % 4 == 0 && out.length() < ROPE + 12) {
                    Vec3 waist = player.position().add(0, 0.9, 0);
                    for (int i = 0; i <= 10; i++) {
                        double share = i / 10.0;
                        Vec3 at = knot.lerp(waist, share).add(0, -0.5 * share * (1 - share) * 4, 0);
                        level.sendParticles(new DustParticleOptions(0xB08A4A, 0.7F), at.x, at.y, at.z, 1, 0, 0, 0, 0);
                    }
                }
            }
            if (ticks < 50) {
                if (ticks % 20 == 1) {
                    tell(players, "bees.how", Component.keybind("key.dragonblocksuper.dodge"));
                }
                return;
            }
            int now = (ticks - 50) % GAP;
            ServerPlayer target = players.get(count() % players.size());
            if (now == 0) {
                if (bee != null) {
                    bee.discard();
                }
                double angle = level.getRandom().nextDouble() * Math.PI * 2;
                from = spot(Math.cos(angle) * 8, 2.6, Math.sin(angle) * 8);
                bee = bee(from);
                bee.playSound(SoundEvents.BEE_LOOP_AGGRESSIVE, 1, 1);
                stung = false;
            }
            if (bee == null) {
                return;
            }
            if (now <= AIMED) {
                Vec3 chest = target.position().add(0, 0.9, 0);
                to = chest.add(chest.subtract(from).multiply(1, 0, 1).normalize().scale(6));
                float yaw = (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
                bee.setYRot(yaw);
                bee.setYBodyRot(yaw);
                bee.setYHeadRot(yaw);
            }
            if (now < START) {
                if (now % 3 == 0) {
                    for (double share = 0; share < 1; share += 0.05) {
                        Vec3 at = from.lerp(to, share);
                        level.sendParticles(RED, at.x, Math.max(at.y, middle.getY() + 0.3), at.z, 1, 0.02, 0.02, 0.02, 0);
                    }
                }
                return;
            }
            double share = Math.min(1, (now - START) / (double) LENGTH);
            Vec3 at = from.lerp(to, share);
            bee.setPos(at.x, Math.max(at.y, middle.getY() + 0.3), at.z);
            for (var player : players) {
                if (!stung && share < 1 && player.getBoundingBox().inflate(0.3).contains(bee.position().add(0, 0.25, 0))) {
                    stung = true;
                    sting(player, level.damageSources().mobAttack(bee), 1);
                }
            }
            if (now == GAP - 1) {
                if (!stung) {
                    setCount(count() + 1);
                }
                if (count() >= SWOOPS) {
                    succeed();
                }
            }
        }

        @Override
        protected void end(boolean won) {
            if (bee != null) {
                bee.discard();
            }
            super.end(won);
        }
    }

    /** Out from the beach and back, with somebody hungry behind. */
    private static final class SharkSwim extends Staged {
        static final double[][] BUOYS = {{0, 14}, {12, 18}, {23, 14}, {12, 23}, {-4, 20}, {-17, 17}, {-7, 13}, {0, 5}};
        private static final int SHARK_FROM = 2;
        private static final double SPEED = 0.14;
        private StoryNpc shark;
        private int fedUp;

        SharkSwim(ServerLevel level, Identifier site, BlockPos middle) {
            super(level, site, middle, "shark_swim");
        }

        private Vec3 buoy(int number) {
            return spot(BUOYS[number][0], 0, BUOYS[number][1]);
        }

        @Override
        protected void fight(List<ServerPlayer> players) {
            advance();
            Vec3 next = buoy(count());
            for (var player : players) {
                if (flat(player.position(), next) < 2.6 && onFoot(player) && !player.isPassenger()) {
                    level.playSound(null, player.blockPosition(), ModSounds.STORY_QUEST_STEP.get(),
                            net.minecraft.sounds.SoundSource.PLAYERS, 0.6F, 0.9F + 0.06F * count());
                    setCount(count() + 1);
                    if (count() == BUOYS.length) {
                        succeed();
                        return;
                    }
                    next = buoy(count());
                    break;
                }
            }
            if (ticks % 5 == 0) {
                for (var player : players) {
                    mark(player, next);
                    player.sendOverlayMessage(Component.translatable(onFoot(player) ? "message.dragonblocksuper.swim.next"
                            : "message.dragonblocksuper.swim.by_yourself", arrowTo(player, next),
                            Math.round(flat(player.position(), next))));
                }
            }
            hunt(players);
        }

        private void hunt(List<ServerPlayer> players) {
            if (count() < SHARK_FROM) {
                return;
            }
            double surface = level.getSeaLevel() - 1.35;
            if (shark == null || shark.isRemoved()) {
                Vec3 at = buoy(count() < 4 ? 3 : 1);
                if (level.getFluidState(BlockPos.containing(at.x, surface, at.z)).isEmpty()) {
                    return;
                }
                shark = actor(CharacterKind.SHARK, null, new Vec3(at.x, surface, at.z), players.getFirst().position());
                players.getFirst().playSound(SoundEvents.ELDER_GUARDIAN_CURSE, 0.3F, 1.4F);
            }
            if (fedUp > 0) {
                fedUp--;
            }
            ServerPlayer prey = players.stream().min(java.util.Comparator.comparingDouble(shark::distanceToSqr)).orElseThrow();
            Vec3 line = prey.position().subtract(shark.position()).multiply(1, 0, 1);
            if (line.length() > 0.4) {
                Vec3 step = line.normalize().scale(fedUp > 0 ? -SPEED * 0.8 : SPEED);
                Vec3 to = shark.position().add(step);
                // It turns away where the water gets shallow.
                if (!level.getFluidState(BlockPos.containing(to.x, surface - 0.3, to.z)).isEmpty()) {
                    float wanted = (float) Math.toDegrees(Math.atan2(-step.x, step.z));
                    turn(shark, shark.getYRot() + Mth.clamp(Mth.wrapDegrees(wanted - shark.getYRot()), -9, 9));
                    shark.setPos(to.x, surface, to.z);
                }
            }
            if (fedUp == 0 && line.length() < 1.9 && prey.isInWater()) {
                shark.play("bite");
                sting(prey, level.damageSources().mobAttack(shark), 2);
                fedUp = 70;
            }
        }
    }

    /** Eight months in four short exercises. */
    private static final class TrainingMonths extends Staged {
        private static final double[][] RUN = {{-10, 12}, {10, 14}, {12, -5}, {0, 3}};
        private static final int JUMPS = 12;
        private static final int PUNCHES = 12;
        private StoryNpc goku;
        private StoryNpc krillin;
        private int done;
        private int readyAt;
        private final Map<UUID, Boolean> grounded = new HashMap<>();

        TrainingMonths(ServerLevel level, Identifier site, BlockPos middle) {
            super(level, site, middle, "training_months");
        }

        @Override
        protected void begin() {
            goku = actor(CharacterKind.CHILD_GOKU, "child_goku_training", ground(3, 3), spot(0, 0, 0));
            krillin = actor(CharacterKind.KID_KRILLIN, "kid_krillin_gi", ground(-3, 3), spot(0, 0, 0));
            goku.setShell(true);
            krillin.setShell(true);
            subtitles.say(count() + 1);
        }

        private void next() {
            done = 0;
            readyAt = ticks + 50;
            setCount(count() + 1);
            level.playSound(null, middle, ModSounds.STORY_QUEST_STEP.get(), net.minecraft.sounds.SoundSource.PLAYERS, 0.7F, 1);
            if (count() == 4) {
                succeed();
            } else {
                subtitles.say(count() + 1);
            }
        }

        @Override
        protected void fight(List<ServerPlayer> players) {
            if (lostAnActor()) {
                end(false);
                begin();
            }
            advance();
            boolean spoken = subtitles.tick(players);
            switch (count()) {
                case 1 -> jumps(players, spoken);
                case 2 -> punches(players, spoken);
                default -> run(players, spoken);
            }
        }

        private void run(List<ServerPlayer> players, boolean spoken) {
            Vec3 goal = ground(RUN[done][0], RUN[done][1]);
            for (var player : players) {
                if (flat(player.position(), goal) < 2 && onFoot(player)) {
                    player.playSound(ModSounds.STORY_QUEST_STEP.get(), 0.5F, 1.2F);
                    // The others keep up.
                    walk(goku, ground(RUN[done][0] + 1.6, RUN[done][1]), 50);
                    walk(krillin, ground(RUN[done][0] - 1.6, RUN[done][1]), 62);
                    if (++done == RUN.length) {
                        next();
                    }
                    return;
                }
                if (ticks % 5 == 0) {
                    mark(player, goal);
                    if (!spoken) {
                        player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.training.run",
                                arrowTo(player, goal), Math.round(flat(player.position(), goal))));
                    }
                }
            }
        }

        private void jumps(List<ServerPlayer> players, boolean spoken) {
            if (ticks % 24 == 0) {
                send(goku, goku.position(), 1.4, 14);
            } else if (ticks % 24 == 9) {
                send(krillin, krillin.position(), 1.2, 14);
            }
            for (var player : players) {
                boolean now = player.onGround();
                if (Boolean.TRUE.equals(grounded.put(player.getUUID(), now)) && !now && onFoot(player) && ticks > readyAt) {
                    done++;
                }
            }
            if (ticks % 10 == 0 && !spoken) {
                tell(players, "training.jump", Math.max(0, JUMPS - done));
            }
            if (done >= JUMPS) {
                next();
                walk(goku, ground(2, 0), 20);
            }
        }

        private void punches(List<ServerPlayer> players, boolean spoken) {
            face(goku, players.getFirst().position());
            if (ticks % 5 == 0) {
                level.sendParticles(ORANGE, goku.getX(), goku.getY(1.25), goku.getZ(), 2, 0.1, 0.05, 0.1, 0);
            }
            if (ticks % 10 == 0 && !spoken) {
                tell(players, "training.punch", Math.max(0, PUNCHES - done));
            }
            if (done >= PUNCHES) {
                next();
            }
        }

        @Override
        protected boolean hit(StoryNpc npc, ServerPlayer player, DamageSource source) {
            if (npc != goku || count() != 2 || ticks < readyAt) {
                return false;
            }
            readyAt = ticks + 6;
            done++;
            goku.playSound(SoundEvents.PLAYER_ATTACK_STRONG, 0.8F, 1 + done * 0.04F);
            level.sendParticles(ParticleTypes.CRIT, goku.getX(), goku.getY(0.8), goku.getZ(), 6, 0.3, 0.2, 0.3, 0.1);
            return false;
        }
    }

    /** It rolls while somebody leans on it from behind. */
    private static final class BoulderPush extends Staged {
        private static final double FROM = -6;
        private static final double TO = 8.5;
        private static final double ACROSS = -2;
        private static final double EACH = 0.03;
        private StoryNpc boulder;
        private StoryNpc goku;
        private StoryNpc krillin;
        private double rolled;
        private int pushing;
        private int over;

        BoulderPush(ServerLevel level, Identifier site, BlockPos middle) {
            super(level, site, middle, "boulder");
        }

        @Override
        protected void stage() {
            if (boulder == null && level.isPositionEntityTicking(middle)) {
                boulder = actor(CharacterKind.BOULDER, null, ground(FROM, ACROSS), spot(20, 0, ACROSS));
                goku = actor(CharacterKind.CHILD_GOKU, "child_goku_training", ground(FROM - 1.7, ACROSS - 1), spot(20, 0, ACROSS - 1));
                krillin = actor(CharacterKind.KID_KRILLIN, "kid_krillin_gi", ground(FROM - 1.7, ACROSS + 1), spot(20, 0, ACROSS + 1));
                goku.setShell(true);
                krillin.setShell(true);
            }
        }

        @Override
        protected void fight(List<ServerPlayer> players) {
            if (boulder != null && lostAnActor()) {
                end(false);
                rolled = 0;
            }
            stage();
            if (boulder == null) {
                return;
            }
            advance();
            boolean spoken = subtitles.tick(players);
            if (over > 0) {
                if (++over > 45) {
                    succeed();
                }
                return;
            }
            int pushers = 0;
            for (var player : players) {
                Vec3 to = boulder.position().subtract(player.position());
                if (to.x > 0.7 && to.x < 2.3 && Math.abs(to.z) < 1.5 && Math.abs(to.y) < 1.5
                        && player.getLastClientMoveIntent().x > 0.3) {
                    pushers++;
                }
            }
            if (pushers > 0) {
                double before = rolled;
                rolled += EACH * Math.min(2, pushers);
                if (pushing++ % 44 == 0) {
                    goku.play("push");
                    krillin.play("push");
                }
                if (before == 0) {
                    subtitles.say(1);
                }
                if (before < 7 && rolled >= 7) {
                    subtitles.say(2);
                }
                double x = FROM + rolled;
                boulder.setPos(spot(x, 0, ACROSS).with(net.minecraft.core.Direction.Axis.Y, boulder.getY()));
                goku.setPos(spot(x - 1.7, 0, ACROSS - 1).with(net.minecraft.core.Direction.Axis.Y, goku.getY()));
                krillin.setPos(spot(x - 1.7, 0, ACROSS + 1).with(net.minecraft.core.Direction.Axis.Y, krillin.getY()));
                if (pushing % 6 == 0) {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.defaultBlockState()),
                            boulder.getX(), boulder.getY() + 0.1, boulder.getZ(), 8, 0.7, 0.05, 0.7, 0);
                }
                if (pushing % 16 == 0) {
                    boulder.playSound(SoundEvents.STONE_STEP, 1, 0.5F);
                }
                if (x >= TO) {
                    over = 1;
                    goku.play("cheer");
                    krillin.play("cheer");
                    boulder.playSound(SoundEvents.PLAYER_LEVELUP, 0.6F, 1);
                }
            } else {
                pushing = 0;
            }
            if (ticks % 10 == 0 && !spoken) {
                tell(players, pushers > 0 ? "boulder.left" : "boulder.how", Math.round(Math.max(0, TO - FROM - rolled)));
            }
        }
    }

    /** The new jump, a few times, higher than the trees. */
    private static final class HighJumps extends Staged {
        static final int JUMPS = 3;
        private static final double HIGH = 5.5;
        private final Map<UUID, Double> from = new HashMap<>();
        private final Map<UUID, Boolean> counted = new HashMap<>();
        private StoryNpc goku;
        private StoryNpc krillin;

        HighJumps(ServerLevel level, Identifier site, BlockPos middle) {
            super(level, site, middle, "high_jump");
        }

        @Override
        protected void begin() {
            goku = actor(CharacterKind.CHILD_GOKU, "child_goku_training", ground(4, 3), spot(0, 0, 3));
            krillin = actor(CharacterKind.KID_KRILLIN, "kid_krillin_gi", ground(-4, 3), spot(0, 0, 3));
        }

        @Override
        protected void fight(List<ServerPlayer> players) {
            if (lostAnActor()) {
                end(false);
                begin();
            }
            advance();
            if (ticks % 70 == 10) {
                send(goku, goku.position(), 9, 34);
            } else if (ticks % 70 == 40) {
                send(krillin, krillin.position(), 8, 32);
            }
            for (var player : players) {
                if (player.onGround()) {
                    from.put(player.getUUID(), player.getY());
                    counted.remove(player.getUUID());
                } else if (player.getY() - from.getOrDefault(player.getUUID(), player.getY()) > HIGH && onFoot(player)
                        && counted.put(player.getUUID(), true) == null) {
                    setCount(count() + 1);
                    player.playSound(ModSounds.STORY_QUEST_STEP.get(), 0.6F, 0.9F + 0.15F * count());
                    if (count() >= JUMPS) {
                        succeed();
                        return;
                    }
                }
            }
            if (ticks % 20 == 0) {
                tell(players, "high_jump.how", Component.keybind("key.sneak"), Component.keybind("key.jump"));
            }
        }
    }

    /** The Great Ape breaks up the ring. Stones come down where the crowd is, and somebody has to stand in the way. */
    private static final class CrowdShield extends Staged {
        static final int STONES = 7;
        private static final double[][] PLACES = {{11.5, -6}, {12, 3}, {5, 11}, {-5, 11.5}, {-12, 4}, {-11.5, -5}, {-12, 9}, {12, 9}};
        private static final int FALL = 80;
        private static final int GAP = 95;
        private static final double REACH = 1.9;
        private static final double GROUND = -2;
        private StoryNpc ape;
        private StoryNpc stone;
        private Vec3 under;
        private int at = -1;

        CrowdShield(ServerLevel level, Identifier site, BlockPos middle) {
            super(level, site, middle, "protect_crowd");
        }

        @Override
        protected void begin() {
            ticks = 0;
            ape = actor(CharacterKind.GREAT_APE, null, spot(0, 0, 0), spot(0, 0, 10));
            nightfall();
            ape.play("roar");
            ape.playSound(SoundEvents.ENDER_DRAGON_GROWL, 1, 0.7F);
            subtitles.say(1);
        }

        @Override
        protected void fight(List<ServerPlayer> players) {
            if (ape.isRemoved()) {
                end(false);
                begin();
            }
            advance();
            darken(players);
            if (ticks == 1) {
                // They may still sit where they watched the match from.
                for (int i = 0; i < players.size(); i++) {
                    StoryScene.leaveStand(level, players.get(i), middle, i);
                }
            }
            boolean spoken = subtitles.tick(players);
            if (ticks == 75) {
                subtitles.say(2);
            }
            if (ticks < 110) {
                return;
            }
            int now = (ticks - 110) % GAP;
            if (now == 0) {
                // Never far from the last one.
                at = Math.floorMod(at + (level.getRandom().nextBoolean() ? 1 : 2), PLACES.length);
                under = spot(PLACES[at][0], GROUND, PLACES[at][1]);
                face(ape, under);
                ape.play(count() % 2 == 0 ? "throw" : "stomp");
                ape.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.7F, 0.6F);
                stone = actor(CharacterKind.BOULDER, null, under.add(0, 26, 0), under);
                send(stone, under.add(0, 1.7, 0), 0, FALL);
            }
            if (stone == null) {
                return;
            }
            if (now < FALL && now % 4 == 0) {
                circle(under, REACH, now > FALL - 25 ? RED : ORANGE);
                for (var player : players) {
                    mark(player, under);
                    if (!spoken) {
                        player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.crowd.stand",
                                arrowTo(player, under), Math.round(flat(player.position(), under))));
                    }
                }
            }
            if (now == FALL) {
                var hero = players.stream().filter(player -> flat(player.position(), under) < REACH
                        && Math.abs(player.getY() - under.y) < 2.5).findFirst().orElse(null);
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()),
                        under.x, under.y + 1.8, under.z, 90, 1, 0.6, 1, 0.15);
                stone.playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.8F, 1.1F);
                remove(stone);
                stone = null;
                if (hero == null) {
                    tell(players, "crowd.missed");
                    return;
                }
                hero.swing(InteractionHand.MAIN_HAND, true);
                sting(hero, level.damageSources().mobAttack(ape), 1);
                setCount(count() + 1);
                if (count() >= STONES) {
                    succeed();
                }
            }
        }
    }

    /** Three rocks in the shallows, and the real thing. */
    private static final class WaveLesson extends Staged {
        private static final double[][] ROCKS = {{-8, 13}, {0, 16}, {8, 13}};
        private int over;

        WaveLesson(ServerLevel level, Identifier site, BlockPos middle) {
            super(level, site, middle, "kamehameha_lesson");
        }

        @Override
        protected void begin() {
            for (double[] rock : ROCKS) {
                actor(CharacterKind.BOULDER, null, spot(rock[0], -1.6, rock[1]), spot(0, 0, 0));
            }
        }

        @Override
        protected void fight(List<ServerPlayer> players) {
            if (lostAnActor()) {
                actors().removeIf(StoryNpc::isRemoved);
            }
            if (actors().size() < ROCKS.length - count()) {
                end(false);
                setCount(0);
                begin();
            }
            advance();
            subtitles.tick(players);
            if (over > 0) {
                if (++over > 50) {
                    succeed();
                }
                return;
            }
            if (ticks % 20 == 0) {
                // Two short lines in turn, as one would not fit.
                String how = ticks % 160 < 80 ? "message.dragonblocksuper.wave_lesson.choose" : "message.dragonblocksuper.wave_lesson.how";
                for (var player : players) {
                    player.sendOverlayMessage(Component.translatable(Abilities.hasLearned(player, Moves.KI_WAVE.id())
                            ? how : "message.dragonblocksuper.wave_lesson.missing",
                            Component.keybind("key.dragonblocksuper.fire_technique")));
                }
                for (var rock : actors()) {
                    circle(new Vec3(rock.getX(), rock.getY(1.1), rock.getZ()), 0.9, ORANGE);
                }
            }
        }

        @Override
        protected boolean hit(StoryNpc npc, ServerPlayer player, DamageSource source) {
            if (!(source.getDirectEntity() instanceof KiWaveEntity) || over > 0) {
                return false;
            }
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, npc.getX(), npc.getY(0.5), npc.getZ(), 1, 0, 0, 0, 0);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()),
                    npc.getX(), npc.getY(0.6), npc.getZ(), 80, 1, 0.8, 1, 0.2);
            npc.playSound(ModSounds.KI_EXPLOSION.get(), 1, 1);
            remove(npc);
            setCount(count() + 1);
            if (count() >= ROCKS.length) {
                over = 1;
                subtitles.say(1);
            }
            return true;
        }
    }
}
