package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.entity.ModEntities;
import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.sense.KiSense;
import com.alex2k.dragonblocksuper.story.StorySites;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Roshi teaches Ki Sense: the world goes dark, he hides, and only his Ki shows the way to him. Three times. It ends
 * with the skill learned, whoever found him.
 */
final class SenseLesson extends Encounter {
    static final int FINDS = 3;
    /** A beginner only feels about where someone is, so close is close enough. */
    private static final double FOUND_WITHIN = 6.5;
    private static final int NEAREST = 9;
    private static final int FARTHEST = 18;
    /** Well inside what a beginner feels, from wherever the players are. */
    private static final int FELT_WITHIN = 19;
    private static final int SPOT_TRIES = 60;
    private static final int LAUGH_TICKS = 36;
    private static final int BLIND_TICKS = 60;
    /** Nobody is hurt while they cannot see, but the lesson is no shelter either. */
    private static final int SAFE_TICKS = 4 * 60 * 20;

    private StoryNpc roshi;
    private int laughing;
    private int ticks;

    SenseLesson(ServerLevel level, Identifier site, BlockPos middle) {
        super(level, site, middle);
    }

    @Override
    protected void begin() {
        StorySites.setEmpty(site, true);
    }

    @Override
    protected void fight(List<ServerPlayer> participants) {
        ticks++;
        for (var player : participants) {
            Abilities.grant(player, Abilities.KI_SENSE);
        }
        if (laughing > 0) {
            laugh(participants);
            return;
        }
        if (roshi == null || roshi.isRemoved()) {
            hide(participants);
        }
        if (ticks % 20 == 1) {
            participants.forEach(this::blindfold);
        }
        for (var player : participants) {
            if (KiSense.isOn(player) && player.distanceTo(roshi) < FOUND_WITHIN) {
                found(participants, player);
                return;
            }
        }
    }

    private void blindfold(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLIND_TICKS, 0, true, false, false));
        if (ticks < SAFE_TICKS) {
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, BLIND_TICKS, 4, true, false, false));
        }
        player.sendOverlayMessage(KiSense.isOn(player)
                ? Component.translatable("message.dragonblocksuper.sense_lesson.follow")
                : Component.translatable("message.dragonblocksuper.sense_lesson.start",
                        Component.keybind("key.dragonblocksuper.ki_sense")));
    }

    private void hide(List<ServerPlayer> participants) {
        Vec3 spot = StorySites.standingSpot(level, middle);
        double farthest = Double.MAX_VALUE;
        for (int i = 0; i < SPOT_TRIES; i++) {
            float angle = level.getRandom().nextFloat() * Mth.TWO_PI;
            float distance = Mth.nextInt(level.getRandom(), NEAREST, FARTHEST);
            var place = StorySites.dryGround(level, middle.getX() + Math.round(Mth.cos(angle) * distance),
                    middle.getZ() + Math.round(Mth.sin(angle) * distance));
            if (place.isPresent() && Math.abs(place.get().getY() - middle.getY()) <= 6) {
                Vec3 at = Vec3.atBottomCenterOf(place.get());
                var away = participants.stream().mapToDouble(player -> player.position().distanceTo(at)).summaryStatistics();
                if (away.getMin() > FOUND_WITHIN + 3 && away.getMax() < farthest) {
                    spot = at;
                    farthest = away.getMax();
                    if (farthest <= FELT_WITHIN) {
                        break;
                    }
                }
            }
        }
        roshi = new StoryNpc(ModEntities.CHARACTERS.get(CharacterKind.MASTER_ROSHI).get(), level, CharacterKind.MASTER_ROSHI) {
            @Override
            public boolean hurtServer(ServerLevel world, DamageSource source, float damage) {
                return false;
            }

            @Override
            protected InteractionResult mobInteract(Player player, InteractionHand hand) {
                return InteractionResult.PASS;
            }
        };
        roshi.snapTo(spot, level.getRandom().nextFloat() * 360, 0);
        roshi.settle(site, spot);
        roshi.setBusy(true);
        level.addFreshEntity(roshi);
    }

    private void found(List<ServerPlayer> participants, ServerPlayer finder) {
        setCount(count() + 1);
        laughing = LAUGH_TICKS;
        level.playSound(null, finder.blockPosition(), ModSounds.STORY_QUEST_STEP.get(), SoundSource.PLAYERS, 1,
                1 + count() * 0.15F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, roshi.getX(), roshi.getY(1), roshi.getZ(), 14, 0.5, 0.5, 0.5, 0);
        participants.forEach(player -> {
            open(player);
            player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.sense_lesson.found" + count()));
        });
    }

    /** Eyes open for a moment, so everyone sees who it was. */
    private void laugh(List<ServerPlayer> participants) {
        participants.stream().min(Comparator.comparingDouble(player -> player.distanceToSqr(roshi)))
                .ifPresent(player -> roshi.getLookControl().setLookAt(player));
        if (--laughing > 0) {
            return;
        }
        vanish();
        if (count() >= FINDS) {
            succeed();
        } else {
            // Dark again at once.
            ticks += 20 - ticks % 20;
        }
    }

    private static void open(ServerPlayer player) {
        player.removeEffect(MobEffects.BLINDNESS);
        player.removeEffect(MobEffects.RESISTANCE);
    }

    private void vanish() {
        if (roshi != null && !roshi.isRemoved()) {
            level.sendParticles(ParticleTypes.POOF, roshi.getX(), roshi.getY(0.5), roshi.getZ(), 16, 0.3, 0.6, 0.3, 0.02);
            roshi.discard();
        }
        roshi = null;
    }

    @Override
    protected void end(boolean won) {
        vanish();
        StorySites.setEmpty(site, false);
    }
}
