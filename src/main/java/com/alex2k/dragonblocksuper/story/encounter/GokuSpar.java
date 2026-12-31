package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.story.StorySites;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;

/** A friendly spar nobody can be hurt in. Goku circles, hops back when hit, and taps whoever stands still. */
final class GokuSpar extends Encounter {
    static final int HITS = 5;
    private static final int HIT_PAUSE_TICKS = 10;
    private static final int STILL_TICKS = 50;
    private static final int TAP_PAUSE_TICKS = 60;
    private static final double CIRCLE = 2.6;
    /** He stays around the camp, so the spar cannot be led away from it. */
    private static final double ROAM = 14;

    private final Map<UUID, Still> still = new HashMap<>();
    private StoryNpc goku;
    private float angle;
    private int turn = 1;
    private long nextHitTick;
    private long nextTapTick;

    private record Still(Vec3 position, long since) {
    }

    GokuSpar(ServerLevel level, Identifier site, BlockPos middle) {
        super(level, site, middle);
    }

    @Override
    protected void fight(List<ServerPlayer> participants) {
        // He comes back by himself if something removed him.
        if (goku == null || goku.isRemoved()) {
            goku = StorySites.resident(site, StoryNpc.GOKU).orElse(null);
            if (goku == null) {
                return;
            }
            goku.setBusy(true);
        }
        long now = level.getGameTime();
        ServerPlayer partner = participants.getFirst();
        for (var player : participants) {
            if (goku.distanceToSqr(player) < goku.distanceToSqr(partner)) {
                partner = player;
            }
            Still last = still.get(player.getUUID());
            if (last == null || last.position().distanceToSqr(player.position()) > 1) {
                still.put(player.getUUID(), new Still(player.position(), now));
            }
        }
        goku.getLookControl().setLookAt(partner);
        if (now < nextHitTick) {
            return;
        }
        if (now >= nextTapTick && now - still.get(partner.getUUID()).since() > STILL_TICKS) {
            tap(partner, now);
        } else if (now % 8 == 0) {
            circle(partner);
        }
    }

    private void circle(ServerPlayer partner) {
        if (level.getRandom().nextInt(12) == 0) {
            turn = -turn;
        }
        angle += turn * 0.55F;
        Vec3 spot = partner.position().add(Mth.cos(angle) * CIRCLE, 0, Mth.sin(angle) * CIRCLE);
        Vec3 centre = middle.getBottomCenter();
        if (spot.distanceToSqr(centre) > ROAM * ROAM) {
            spot = centre.add(spot.subtract(centre).normalize().scale(ROAM));
        }
        goku.getNavigation().moveTo(spot.x, spot.y, spot.z, 1.1);
    }

    private void tap(ServerPlayer partner, long now) {
        if (goku.distanceToSqr(partner) > 2.2 * 2.2) {
            goku.getNavigation().moveTo(partner, 1.3);
            return;
        }
        goku.swing(InteractionHand.MAIN_HAND);
        partner.knockback(0.35, goku.getX() - partner.getX(), goku.getZ() - partner.getZ());
        partner.hurtMarked = true;
        goku.playSound(SoundEvents.PLAYER_ATTACK_WEAK, 1.0F, 1.4F);
        nextTapTick = now + TAP_PAUSE_TICKS;
    }

    @Override
    protected boolean struck(StoryNpc npc, ServerPlayer player) {
        long now = level.getGameTime();
        if (npc != goku || now < nextHitTick) {
            return false;
        }
        nextHitTick = now + HIT_PAUSE_TICKS;
        setCount(count() + 1);
        Vec3 back = goku.position().subtract(player.position()).multiply(1, 0, 1).normalize();
        goku.getNavigation().stop();
        goku.setDeltaMovement(back.x * 0.45, 0.32, back.z * 0.45);
        goku.playSound(SoundEvents.PLAYER_ATTACK_STRONG, 1.0F, 1.2F);
        level.sendParticles(ParticleTypes.CRIT, goku.getX(), goku.getY(0.6), goku.getZ(), 8, 0.2, 0.3, 0.2, 0.2);
        if (count() >= HITS) {
            succeed();
        }
        return true;
    }

    @Override
    protected void end(boolean won) {
        if (goku != null) {
            goku.setBusy(false);
        }
    }
}
