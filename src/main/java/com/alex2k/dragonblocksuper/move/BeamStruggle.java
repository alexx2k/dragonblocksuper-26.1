package com.alex2k.dragonblocksuper.move;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.entity.ki.KiBurstEntity;
import com.alex2k.dragonblocksuper.entity.ki.KiWaveEntity;
import com.alex2k.dragonblocksuper.world.BrokenGround;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Two waves that meet head on. Whoever pushes harder drives the meeting point toward the other, who takes the whole
 * wave once it arrives. Tapping the fire key pushes, and a stronger wave helps.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class BeamStruggle {
    /** A fighter of the story who fires a wave of their own. */
    public interface Rival {
        LivingEntity fighter();

        /** How hard they push, from 0 to 1. A player who taps quickly reaches about 0.8. */
        float effort(int ticks);

        /**
         * It is over. The winner's wave has already hurt them if they lost. Hurting the player is up to them.
         *
         * @param other the one they fought, or null if nobody is left or it was a draw
         */
        void ended(boolean won, @Nullable LivingEntity other);
    }

    private static final int LONGEST = 20 * 9;
    private static final double CLOSEST = 3;
    private static final double FARTHEST = 72;
    /** Share of the way per tick when one side pushes with all they have and the other does nothing. */
    private static final float SPEED = 0.011F;
    /** How much of a full push a wave gains by being 2.7 times as strong as the other. */
    private static final float ADVANTAGE = 0.35F;
    private static final float WINNER_DAMAGE = 1.25F;

    private static final List<BeamStruggle> ALL = new ArrayList<>();

    private final ServerLevel level;
    private final KiWaveEntity one;
    private final KiWaveEntity other;
    /** Where they meet, as the share of the way that belongs to the first. */
    private float balance;
    private int ticks;

    private BeamStruggle(ServerLevel level, KiWaveEntity one, KiWaveEntity other, float balance) {
        this.level = level;
        this.one = one;
        this.other = other;
        this.balance = Math.clamp(balance, 0.3F, 0.7F);
    }

    /** Looks for a wave coming the other way. */
    public static boolean tryStart(ServerLevel level, KiWaveEntity wave) {
        var fighter = wave.fighter();
        if (fighter == null) {
            return false;
        }
        for (var rival : level.getEntitiesOfClass(KiWaveEntity.class, wave.getBoundingBox().inflate(FARTHEST))) {
            var enemy = rival.fighter();
            if (rival == wave || enemy == null || enemy == fighter || rival.isStruggling() || rival.isFading()
                    || !KiAttacks.canHit(fighter, enemy) || !KiAttacks.canHit(enemy, fighter)) {
                continue;
            }
            Vec3 way = rival.position().subtract(wave.position());
            double distance = way.length();
            double along = way.dot(wave.getLookAngle());
            double aside = way.subtract(wave.getLookAngle().scale(along)).length();
            if (distance < CLOSEST || distance > FARTHEST || along <= 0 || aside > 1.3 + wave.getWidth() + rival.getWidth()
                    || wave.getLookAngle().dot(rival.getLookAngle()) > -0.8
                    || wave.getLength() + rival.getLength() < distance - 0.5) {
                continue;
            }
            var struggle = new BeamStruggle(level, wave, rival,
                    wave.getLength() / Math.max(0.1F, wave.getLength() + rival.getLength()));
            wave.meet(rival);
            rival.meet(wave);
            for (var side : List.of(wave, rival)) {
                if (side.caster() != null) {
                    MoveCasting.struggle(side.caster());
                }
            }
            ALL.add(struggle);
            struggle.place();
            struggle.sound(ModSounds.KI_EXPLOSION.get(), 0.7F, 1.5F);
            return true;
        }
        return false;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        ALL.removeIf(BeamStruggle::advance);
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        ALL.clear();
    }

    private static boolean holds(KiWaveEntity wave) {
        var fighter = wave.fighter();
        return !wave.isRemoved() && fighter != null && fighter.isAlive() && !fighter.isRemoved()
                && fighter.level() == wave.level()
                && (wave.caster() == null || MoveCasting.isStruggling(wave.caster()));
    }

    private static float effort(KiWaveEntity wave, int ticks) {
        return wave.caster() != null ? MoveCasting.effort(wave.caster()) : wave.rival().effort(ticks);
    }

    /** Returns whether it is over. */
    private boolean advance() {
        ticks++;
        boolean oneHolds = holds(one);
        boolean otherHolds = holds(other);
        if (!oneHolds || !otherHolds) {
            // Letting go means taking it.
            finish(oneHolds ? one : otherHolds ? other : null);
            return true;
        }
        double distance = one.fighter().distanceTo(other.fighter());
        if (distance < CLOSEST - 1 || distance > FARTHEST || ticks % 5 == 0 && isBlocked()) {
            finish(null);
            return true;
        }
        // A wave without damage belongs to the story, and is always a match for the other.
        float advantage = one.damage() <= 0 || other.damage() <= 0 ? 0
                : Math.clamp((float) Math.log(one.damage() / other.damage()), -1.5F, 1.5F) * ADVANTAGE;
        float push = effort(one, ticks) - effort(other, ticks) + advantage;
        // Gets more violent, so an even match is decided in the end.
        balance += push * SPEED * (1 + ticks / 90.0F);
        if (balance >= 0.97F || balance <= 0.03F || ticks >= LONGEST) {
            finish(ticks >= LONGEST && Math.abs(balance - 0.5F) < 0.08F ? null : balance > 0.5F ? one : other);
            return true;
        }
        place();
        if (ticks % 9 == 0) {
            sound(ModSounds.KI_CRACKLE.get(), 1, 0.8F + ticks / 300.0F);
        }
        Vec3 at = meeting();
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 5, 0.3, 0.3, 0.3, 0.6);
        return false;
    }

    private boolean isBlocked() {
        return level.clip(new ClipContext(one.fighter().getEyePosition(), other.fighter().getEyePosition(),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, one)).getType() != HitResult.Type.MISS;
    }

    private Vec3 meeting() {
        return one.position().add(one.getLookAngle().scale(one.getLength()));
    }

    /** Both waves point at each other, and end where they meet. */
    private void place() {
        Vec3 from = one.fighter().getEyePosition();
        Vec3 to = other.fighter().getEyePosition();
        Vec3 way = to.subtract(from).normalize();
        one.aim(KiWaveEntity.hands(from, way), way);
        other.aim(KiWaveEntity.hands(to, way.reverse()), way.reverse());
        float distance = (float) one.position().distanceTo(other.position());
        one.stretch(distance * balance);
        other.stretch(distance * (1 - balance));
    }

    private void finish(KiWaveEntity winner) {
        Vec3 at = meeting();
        for (var wave : List.of(one, other)) {
            if (wave.caster() != null) {
                MoveCasting.struggleEnded(wave.caster());
            }
        }
        if (winner == null) {
            explode(at, 2.4F);
            for (var wave : List.of(one, other)) {
                var fighter = wave.fighter();
                wave.finish();
                if (wave.rival() != null) {
                    wave.rival().ended(false, null);
                } else if (fighter != null && fighter.isAlive()) {
                    Vec3 back = fighter.position().subtract(at).multiply(1, 0, 1).normalize();
                    fighter.push(back.x * 0.9, 0.3, back.z * 0.9);
                    fighter.hurtMarked = true;
                }
            }
            return;
        }
        var loser = winner == one ? other : one;
        var beaten = loser.fighter();
        loser.finish();
        if (beaten == null || beaten.isRemoved()) {
            winner.finish();
            for (var wave : List.of(winner, loser)) {
                if (wave.rival() != null) {
                    wave.rival().ended(wave == winner, null);
                }
            }
            return;
        }
        winner.stretch((float) winner.position().distanceTo(beaten.getBoundingBox().getCenter()) + 1);
        Vec3 body = beaten.getBoundingBox().getCenter();
        explode(body, 3);
        if (winner.caster() != null && beaten.isAlive()) {
            beaten.invulnerableTime = 0;
            Vec3 way = winner.getLookAngle();
            KiAttacks.hit(level, winner, winner.caster(), beaten, winner.damage() * WINNER_DAMAGE,
                    new Vec3(way.x * 1.2, 0.4, way.z * 1.2));
            BrokenGround.crater(level, body, 2.8F, winner.caster());
        }
        if (winner.rival() != null) {
            winner.rival().ended(true, beaten);
        }
        if (loser.rival() != null) {
            loser.rival().ended(false, winner.fighter());
        }
        winner.finish();
    }

    private void explode(Vec3 at, float radius) {
        level.addFreshEntity(KiBurstEntity.flare(level, at, radius, one.getColour(), other.getCore(), MoveTrim.CLASSIC));
        level.playSound(null, at.x, at.y, at.z, ModSounds.KI_EXPLOSION.get(), SoundSource.PLAYERS, 1, 0.9F);
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        Vec3 at = meeting();
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, Mth.clamp(pitch, 0.5F, 2));
    }
}
