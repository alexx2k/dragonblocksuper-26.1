package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.entity.ModEntities;
import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.entity.ki.KiWaveEntity;
import com.alex2k.dragonblocksuper.move.BeamStruggle;
import com.alex2k.dragonblocksuper.story.Challenges;
import com.alex2k.dragonblocksuper.story.StorySites;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * A friendly match at Kame House. The partner comes in with short combinations, backs off, and now and then uses the
 * move they are known for, always with a warning. Nobody is beaten for real: the last blow is held back.
 */
final class SparFight extends ArenaFight {
    /** @param strength damage of a punch against someone with 20 health */
    private enum Partner {
        GOKU(CharacterKind.CHILD_GOKU, "turtle_hermit", 60, 2, 1.45),
        YAMCHA(CharacterKind.YAMCHA, "desert_bandit", 65, 2.1F, 1.4),
        ROSHI(CharacterKind.MASTER_ROSHI, "full_moon", 75, 2.4F, 1.25);

        final CharacterKind kind;
        final String quest;
        final int health;
        final float strength;
        final double speed;

        Partner(CharacterKind kind, String quest, int health, float strength, double speed) {
            this.kind = kind;
            this.quest = quest;
            this.health = health;
            this.strength = strength;
            this.speed = speed;
        }

        String encounter() {
            return "spar_" + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private enum Act { APPROACH, COMBO, BACK_OFF, SPECIAL }

    private static final int COMBO_GAP = 11;
    private static final double REACH = 2.3;
    private static final int LEAP_WARNING = 18;
    private static final int WAVE_WARNING = 44;
    private static final int WAVE_LENGTH = 14;
    private static final float LEAST_HEALTH = 2;

    private final Partner partner;
    private Act act = Act.APPROACH;
    private int since;
    private int special = 120;
    private Vec3 direction = Vec3.ZERO;
    private int bow;
    /** Roshi's wave while it is out, and whether a struggle with it was just decided. */
    private KiWaveEntity beam;
    private boolean decided;

    private SparFight(ServerLevel level, Identifier site, BlockPos middle, Partner partner) {
        super(level, site, middle, partner.kind, partner.encounter(), partner.quest, partner.health);
        this.partner = partner;
    }

    static void register() {
        for (var partner : Partner.values()) {
            Encounters.register(ChapterFights.id(partner.encounter()), new Encounters.Type(0,
                    (level, site, middle) -> new SparFight(level, site, middle, partner)));
        }
    }

    private EntityType<?> resident() {
        return partner == Partner.GOKU ? ModEntities.CHILD_GOKU.get() : ModEntities.CHARACTERS.get(partner.kind).get();
    }

    @Override
    protected void enter() {
        // Otherwise the one who lives here would stand and watch themselves.
        if (!ImageTraining.isMind(level)) {
            StorySites.setAway(resident(), true);
        }
    }

    @Override
    protected void left() {
        if (!ImageTraining.isMind(level)) {
            StorySites.setAway(resident(), false);
        }
    }

    @Override
    protected float largestHit() {
        return 0.1F;
    }

    private void next(Act what) {
        act = what;
        since = 0;
        boss.setGlowingTag(false);
    }

    @Override
    protected void act(List<ServerPlayer> players, ServerPlayer closest) {
        if (health <= 0) {
            finish(closest);
            return;
        }
        since++;
        switch (act) {
            case APPROACH -> approach(closest);
            case COMBO -> combo(closest);
            case BACK_OFF -> {
                boss.getLookControl().setLookAt(closest);
                if (since == 1) {
                    Vec3 away = boss.position().subtract(aim(closest).scale(6));
                    boss.getNavigation().moveTo(away.x, away.y, away.z, partner.speed);
                }
                if (since > 26) {
                    next(Act.APPROACH);
                }
            }
            case SPECIAL -> {
                if (partner == Partner.ROSHI) {
                    wave(players, closest);
                } else {
                    leap(players, closest);
                }
            }
        }
    }

    private void approach(ServerPlayer closest) {
        pursue(closest, partner.speed);
        double distance = boss.distanceToSqr(closest);
        if (ticks >= special && distance < 11 * 11 && distance > 3 * 3 && boss.hasLineOfSight(closest)) {
            next(Act.SPECIAL);
        } else if (distance < REACH * REACH) {
            next(Act.COMBO);
        }
    }

    /** Three blows, spaced beyond vanilla's hurt immunity, so each can be blocked, dodged or answered. */
    private void combo(ServerPlayer closest) {
        boss.getLookControl().setLookAt(closest);
        if (since % COMBO_GAP == 5) {
            boss.swing(InteractionHand.MAIN_HAND);
        }
        if (since % COMBO_GAP == 8 && boss.distanceToSqr(closest) < REACH * REACH) {
            attack(closest, partner.strength);
        }
        if (boss.distanceToSqr(closest) > REACH * REACH) {
            pursue(closest, partner.speed);
        }
        if (since >= 3 * COMBO_GAP) {
            next(Act.BACK_OFF);
        }
    }

    /** Goku's leaping kick and Yamcha's Wolf Fang: a marked line, then a dash along it. */
    private void leap(List<ServerPlayer> players, ServerPlayer closest) {
        if (since == 1) {
            direction = aim(closest);
            boss.getNavigation().stop();
            boss.play(partner == Partner.YAMCHA ? "wolf_fang" : "hop_back");
        }
        face(direction);
        if (since <= LEAP_WARNING) {
            warn(LEAP_WARNING - since);
            if (since % 4 == 1) {
                line(boss.position(), direction, 7);
            }
            return;
        }
        int elapsed = since - LEAP_WARNING;
        if (elapsed == 1) {
            boss.playSound(ModSounds.DODGE_STEP.get(), 1, 0.9F);
            boss.setDeltaMovement(direction.x * 0.95, 0.24, direction.z * 0.95);
        } else if (elapsed < 9) {
            boss.setDeltaMovement(direction.x * 0.8, boss.getDeltaMovement().y, direction.z * 0.8);
        }
        if (elapsed == 5) {
            boss.swing(InteractionHand.MAIN_HAND);
        }
        for (var player : players) {
            if (elapsed < 10 && boss.distanceToSqr(player) < 1.7 * 1.7) {
                attack(player, partner.strength * 2);
                player.knockback(0.6, -direction.x, -direction.z);
                elapsed = 10;
            }
        }
        if (elapsed >= 10) {
            boss.setDeltaMovement(direction.x * 0.1, boss.getDeltaMovement().y, direction.z * 0.1);
            endSpecial();
        }
    }

    /** Roshi's Kamehameha. It keeps to the line it was aimed along when he was half ready. */
    private void wave(List<ServerPlayer> players, ServerPlayer closest) {
        if (decided) {
            decided = false;
            beam = null;
            endSpecial();
            return;
        }
        if (beam != null && beam.isStruggling()) {
            // Everything else waits for that.
            since = WAVE_WARNING + 5;
            boss.getNavigation().stop();
            face(beam.getLookAngle().multiply(1, 0, 1).normalize());
            return;
        }
        if (since == 1) {
            beam = null;
            boss.getNavigation().stop();
            boss.play("kamehameha_charge");
            boss.playSound(ModSounds.KI_CHARGE_START.get(), 1, 0.9F);
        }
        if (since < WAVE_WARNING / 2) {
            direction = closest.getEyePosition().subtract(boss.getEyePosition()).normalize();
        }
        Vec3 flat = direction.multiply(1, 0, 1);
        if (flat.lengthSqr() < 1.0E-4) {
            direction = aim(closest);
            flat = direction;
        }
        face(flat.normalize());
        Vec3 hands = boss.getEyePosition().add(flat.normalize().scale(0.9)).add(0, -0.35, 0);
        if (since <= WAVE_WARNING) {
            warn(WAVE_WARNING - since);
            if (since >= WAVE_WARNING / 2 && since % 4 == 0) {
                line(hands.add(0, -0.3, 0), direction, 14);
            }
            return;
        }
        if (since == WAVE_WARNING + 1) {
            boss.playSound(ModSounds.KI_WAVE_FIRE.get(), 1, 1);
            beam = KiWaveEntity.scene(level, hands, hands.add(direction.scale(16)), 0.55F, 0x42CFFF, 0xFFFFFF, WAVE_LENGTH)
                    .of(new Master());
            level.addFreshEntity(beam);
        }
        if (since == WAVE_WARNING + 4) {
            for (var player : players) {
                Vec3 middle = player.getBoundingBox().getCenter().subtract(hands);
                double along = middle.dot(direction);
                if (along > 0 && along < 16 && middle.subtract(direction.scale(along)).length() < 1.1) {
                    attack(player, partner.strength * 2.4F);
                    player.knockback(0.8, -direction.x, -direction.z);
                }
            }
        }
        if (since >= WAVE_WARNING + WAVE_LENGTH + 6) {
            endSpecial();
        }
    }

    /** Roshi answers a wave with his own. He pushes in waves himself, so there are moments to gain ground. */
    private final class Master implements BeamStruggle.Rival {
        @Override
        public LivingEntity fighter() {
            return boss;
        }

        @Override
        public float effort(int ticks) {
            return 0.55F + 0.15F * (float) Math.sin(ticks * 0.12);
        }

        @Override
        public void ended(boolean won, LivingEntity other) {
            decided = true;
            if (won && other instanceof ServerPlayer player) {
                attack(player, partner.strength * 2.4F);
                player.knockback(0.8, -direction.x, -direction.z);
            }
        }
    }

    private void endSpecial() {
        special = ticks + 150;
        next(Act.BACK_OFF);
    }

    /** Blows grow with the health of whoever takes them, so they stay worth avoiding and training still helps. */
    @Override
    protected void attack(ServerPlayer player, float damage) {
        if (player.isCreative() || !boss.hasLineOfSight(player)) {
            return;
        }
        float blow = damage * Math.max(1, player.getMaxHealth() / 20);
        if (player.getHealth() + player.getAbsorptionAmount() <= Math.max(LEAST_HEALTH, blow * hardness)) {
            if (!ImageTraining.isMind(level)) {
                Challenges.lost(player, boss.getDisplayName());
            }
            boss.setGlowingTag(false);
            boss.getNavigation().stop();
            endWhenLeft();
            return;
        }
        super.attack(player, blow);
    }

    private void finish(ServerPlayer closest) {
        if (bow++ == 0) {
            boss.setGlowingTag(false);
            boss.getNavigation().stop();
            boss.playSound(SoundEvents.PLAYER_LEVELUP, 0.5F, 1.4F);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, boss.getX(), boss.getY(1), boss.getZ(), 12, 0.5, 0.4, 0.5, 0);
        }
        boss.getLookControl().setLookAt(closest);
        if (bow > 25) {
            succeed();
        }
    }
}
