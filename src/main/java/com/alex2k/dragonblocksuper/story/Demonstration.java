package com.alex2k.dragonblocksuper.story;

import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.entity.ki.KiBurstEntity;
import com.alex2k.dragonblocksuper.entity.ki.KiProjectileEntity;
import com.alex2k.dragonblocksuper.entity.ki.KiWaveEntity;
import com.alex2k.dragonblocksuper.move.Move;
import com.alex2k.dragonblocksuper.move.MoveStyle;
import com.alex2k.dragonblocksuper.move.MoveTrim;
import com.alex2k.dragonblocksuper.move.Moves;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.ability.Ability;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.story.entity.Nimbus;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

/**
 * Nobody is taught a move or skill they have never seen. Roshi, at Kame House, shows whatever a player's level has
 * reached, one thing at a time and harmlessly. Everyone who watches has seen it.
 */
public final class Demonstration {
    private static final int TURN_TICKS = 15;
    private static final float TURN = 14;
    private static final int COLOR = 0x42CFFF;
    private static final int CORE = 0xFFFFFF;
    private static final DustParticleOptions THOUGHT = new DustParticleOptions(0x7C6CF0, 1.2F);
    private static final double CLEAR_WAY = 18;
    private static final int BOLTS = 7;
    private static final int BOLT_GAP = 6;

    /**
     * What Roshi does for something.
     *
     * @param clip    his movement, as in {@code tools/chapter_1/moves.py}
     * @param release the tick of it at which the energy leaves
     * @param length  ticks until he is done
     * @param facing  whether he looks at whoever asked instead of past them
     */
    private enum Act {
        BLAST(12, 34, false), WAVE(40, 96, false), BOMB(44, 72, false), BURST(32, 62, true),
        BARRAGE(14, 66, false), FLASH(26, 56, true), DISC(32, 58, false),
        HEAVY_BLOW(16, 46, false), FOCUS(24, 90, true);

        final int release;
        final int length;
        final boolean facing;

        Act(int release, int length, boolean facing) {
            this.release = release;
            this.length = length;
            this.facing = facing;
        }

        String clip() {
            return "show_" + name().toLowerCase(java.util.Locale.ROOT);
        }

        static Act of(Ability ability) {
            return ability.id().equals(Abilities.HEAVY_BLOW.id()) ? HEAVY_BLOW
                    : Moves.find(ability.id()).map(move -> valueOf(move.style().name())).orElse(FOCUS);
        }
    }

    private static final class Running {
        final StoryNpc roshi;
        final Ability ability;
        final Act act;
        final UUID asked;
        final float yaw;
        final Set<UUID> watched = new HashSet<>();
        int ticks;
        ArmorStand strawMan;

        Running(StoryNpc roshi, Ability ability, ServerPlayer asked) {
            this.roshi = roshi;
            this.ability = ability;
            this.asked = asked.getUUID();
            act = Act.of(ability);
            yaw = direction(roshi, asked, act.facing);
        }

        ServerLevel level() {
            return (ServerLevel) roshi.level();
        }
    }

    private static final List<Running> RUNNING = new ArrayList<>();

    private Demonstration() {
    }

    /** What Roshi would show this player now. */
    static Optional<Ability> next(Player player, StoryNpc roshi) {
        return StorySites.HOUSE.equals(roshi.site()) ? waiting(player).stream().findFirst() : Optional.empty();
    }

    private static List<Ability> waiting(Player player) {
        // The story has its own moment for the wave.
        return Abilities.unseen(player).stream()
                .filter(ability -> !ability.id().equals(Moves.KI_WAVE.id()) || Story.sawKiWave(player)).toList();
    }

    /** Says that there is something to see, without naming it. */
    static void remind(ServerPlayer player) {
        if (Nimbus.earned(player) && !waiting(player).isEmpty()) {
            player.sendSystemMessage(Component.translatable("message.dragonblocksuper.ability.ready"));
        }
    }

    /** The same, but only if it is the level they just reached that made the difference. */
    public static void levelReached(ServerPlayer player) {
        int level = PlayerDataHelper.get(player).getLevel();
        if (waiting(player).stream().anyMatch(ability -> ability.unlockLevel() == level)) {
            remind(player);
        }
    }

    static boolean isBusy(StoryNpc npc) {
        return RUNNING.stream().anyMatch(running -> running.roshi == npc);
    }

    static void start(ServerPlayer player, StoryNpc roshi) {
        if (!isBusy(roshi)) {
            next(player, roshi).ifPresent(ability -> {
                roshi.setBusy(true);
                roshi.getNavigation().stop();
                roshi.setNoAi(true);
                RUNNING.add(new Running(roshi, ability, player));
            });
        }
    }

    /** Across the view of whoever asked, to the side with more room, so they see all of it. */
    private static float direction(StoryNpc roshi, ServerPlayer player, boolean facing) {
        Vec3 way = player.position().subtract(roshi.position());
        float toward = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        if (facing) {
            return toward;
        }
        return room(roshi, toward + 90) >= room(roshi, toward - 90) ? toward + 90 : toward - 90;
    }

    private static double room(StoryNpc roshi, float yaw) {
        Vec3 from = roshi.getEyePosition();
        return roshi.level().clip(new ClipContext(from, from.add(Vec3.directionFromRotation(-6, yaw).scale(CLEAR_WAY)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, roshi)).getLocation().distanceTo(from);
    }

    /** Call on the server each tick. */
    static void tick() {
        for (var running : List.copyOf(RUNNING)) {
            if (running.roshi.isRemoved() || running.ticks >= TURN_TICKS + running.act.length) {
                RUNNING.remove(running);
                end(running);
            } else {
                advance(running);
            }
        }
    }

    private static void advance(Running running) {
        var roshi = running.roshi;
        float yaw = Mth.approachDegrees(roshi.getYRot(), running.yaw, TURN);
        roshi.setYRot(yaw);
        roshi.setYBodyRot(yaw);
        roshi.setYHeadRot(yaw);
        roshi.setXRot(0);
        int tick = running.ticks++ - TURN_TICKS;
        if (tick == -1 && running.act == Act.HEAVY_BLOW) {
            running.strawMan = strawMan(running);
        }
        if (tick == 0) {
            roshi.play(running.act.clip());
            if (running.act != Act.BLAST && running.act != Act.BARRAGE && running.act != Act.HEAVY_BLOW) {
                sound(running, ModSounds.KI_CHARGE_START.get(), 0.8F);
            }
        }
        int since = tick - running.act.release;
        if (since >= 0) {
            perform(running, since);
            if (since < 20) {
                for (var player : running.level().players()) {
                    if (Abilities.isWatching(player, roshi)) {
                        running.watched.add(player.getUUID());
                    }
                }
            }
        } else if (tick > 4 && tick % 3 == 0 && running.act != Act.HEAVY_BLOW && running.act != Act.FOCUS
                && running.act != Act.BURST) {
            Vec3 energy = energy(running);
            running.level().addFreshEntity(KiBurstEntity.flare(running.level(), energy, gathered(running), COLOR, CORE,
                    MoveTrim.CLASSIC));
        }
    }

    /** Where the energy gathers, and where it leaves from. */
    private static Vec3 energy(Running running) {
        var roshi = running.roshi;
        Vec3 ahead = Vec3.directionFromRotation(0, running.yaw);
        Vec3 right = Vec3.directionFromRotation(0, running.yaw + 90);
        boolean gathering = running.ticks - TURN_TICKS <= running.act.release;
        return roshi.position().add(switch (running.act) {
            // Cupped at the hip, then pushed out in front.
            case WAVE -> gathering ? ahead.scale(-0.05).add(right.scale(0.45)).add(0, 0.95, 0) : ahead.scale(0.8).add(0, 1.15, 0);
            case BOMB -> new Vec3(0, 1.9 + gathered(running), 0);
            case DISC -> right.scale(0.5).add(0, 1.9, 0);
            case FLASH -> ahead.scale(0.45).add(0, 1.4, 0);
            case BURST, FOCUS, HEAVY_BLOW -> new Vec3(0, 0.9, 0);
            default -> ahead.scale(0.75).add(right.scale(0.18)).add(0, 1.1, 0);
        });
    }

    /** Radius of the energy so far. Only a bomb gets big before it is thrown. */
    private static float gathered(Running running) {
        float share = Math.clamp((float) (running.ticks - TURN_TICKS) / running.act.release, 0, 1);
        return running.act == Act.BOMB ? 0.15F + (size(running) - 0.15F) * share : 0.12F + 0.14F * share;
    }

    private static float size(Running running) {
        // An addon may have something enormous. This is somebody's garden.
        float size = Moves.find(running.ability.id()).map(Move::size).orElse(1.0F);
        return Math.clamp(size, 0.15F, running.act == Act.BURST ? 5 : 1);
    }

    private static void perform(Running running, int since) {
        var level = running.level();
        var roshi = running.roshi;
        Vec3 from = energy(running);
        Vec3 way = Vec3.directionFromRotation(-6, running.yaw);
        if (running.act == Act.BARRAGE) {
            if (since % BOLT_GAP == 0 && since / BOLT_GAP < BOLTS) {
                Vec3 across = Vec3.directionFromRotation(0, running.yaw + 90).scale(since / BOLT_GAP % 2 == 0 ? 0.05 : -0.4);
                launch(running, MoveStyle.BLAST, from.add(across), way, 1.5);
                sound(running, ModSounds.KI_BLAST.get(), 0.6F);
            }
            return;
        }
        if (running.act == Act.FOCUS) {
            if (since % 2 == 0 && since < 50) {
                double turn = since * 0.35;
                level.sendParticles(THOUGHT, roshi.getX() + Math.cos(turn) * 0.8, roshi.getY() + 0.3 + since * 0.035,
                        roshi.getZ() + Math.sin(turn) * 0.8, 2, 0.04, 0.04, 0.04, 0);
            }
            return;
        }
        if (since > 0) {
            return;
        }
        switch (running.act) {
            case BLAST -> {
                launch(running, MoveStyle.BLAST, from, way, 1.5);
                sound(running, ModSounds.KI_BLAST.get(), 0.8F);
            }
            case WAVE -> {
                level.addFreshEntity(KiWaveEntity.scene(level, from, from.add(way.scale(16)), size(running), COLOR, CORE, 32));
                sound(running, ModSounds.KI_WAVE_FIRE.get(), 1);
            }
            case BOMB -> {
                launch(running, MoveStyle.BOMB, from, way, 0.8);
                sound(running, ModSounds.KI_BOMB_THROW.get(), 1);
            }
            case DISC -> {
                launch(running, MoveStyle.DISC, from, way, 1.1);
                sound(running, ModSounds.KI_DISC_THROW.get(), 1);
            }
            case BURST -> {
                level.addFreshEntity(KiBurstEntity.of(level, roshi, from, size(running), 0, COLOR, CORE, true, MoveTrim.CLASSIC));
                sound(running, ModSounds.KI_BURST.get(), 1);
            }
            case FLASH -> {
                level.addFreshEntity(KiBurstEntity.of(level, roshi, from, 3.2F, 0, 0xFFF3B0, CORE, false, MoveTrim.CLASSIC).asGlare());
                sound(running, ModSounds.KI_FLASH.get(), 1);
            }
            default -> strike(running, way);
        }
    }

    private static void launch(Running running, MoveStyle style, Vec3 from, Vec3 way, double speed) {
        var shown = KiProjectileEntity.shown(running.level(), running.roshi, style, size(running), COLOR);
        shown.launch(from, way, speed, style == MoveStyle.BOMB ? 11 : 30);
        running.level().addFreshEntity(shown);
    }

    /** Someone to hit who does not mind. */
    private static ArmorStand strawMan(Running running) {
        var stand = new ArmorStand(EntityType.ARMOR_STAND, running.level()) {
            @Override
            public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
                // Whatever was hung on it would vanish with it.
                return InteractionResult.PASS;
            }

            @Override
            public boolean shouldBeSaved() {
                return false;
            }
        };
        Vec3 at = running.roshi.position().add(Vec3.directionFromRotation(0, running.yaw).scale(1.15));
        stand.snapTo(at, running.yaw + 180, 0);
        stand.setInvulnerable(true);
        running.level().addFreshEntity(stand);
        poof(stand);
        return stand;
    }

    private static void strike(Running running, Vec3 way) {
        var stand = running.strawMan;
        if (stand == null || stand.isRemoved()) {
            return;
        }
        stand.setDeltaMovement(way.x * 1.3, 0.42, way.z * 1.3);
        stand.needsSync = true;
        sound(running, ModSounds.KI_IMPACT.get(), 1);
        running.level().sendParticles(ParticleTypes.EXPLOSION, stand.getX(), stand.getY(0.6), stand.getZ(), 1, 0, 0, 0, 0);
    }

    private static void poof(ArmorStand stand) {
        ((ServerLevel) stand.level()).sendParticles(ParticleTypes.POOF, stand.getX(), stand.getY(0.5), stand.getZ(), 12,
                0.25, 0.5, 0.25, 0.02);
    }

    private static void sound(Running running, SoundEvent sound, float volume) {
        running.level().playSound(null, running.roshi.blockPosition(), sound, SoundSource.NEUTRAL, volume, 1);
    }

    private static void end(Running running) {
        if (running.strawMan != null && !running.strawMan.isRemoved()) {
            poof(running.strawMan);
            running.strawMan.discard();
        }
        if (!running.roshi.isRemoved()) {
            running.roshi.setNoAi(false);
            running.roshi.setBusy(false);
        }
        for (var player : running.level().players()) {
            if (running.watched.contains(player.getUUID())) {
                Abilities.witness(player, running.ability.id());
            } else if (player.getUUID().equals(running.asked)) {
                player.sendSystemMessage(Component.translatable("message.dragonblocksuper.demonstration.missed"));
            }
        }
    }

    static void clear() {
        RUNNING.clear();
    }
}
