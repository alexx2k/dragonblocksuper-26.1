package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.entity.ModEntities;
import com.alex2k.dragonblocksuper.story.StorySites;
import com.alex2k.dragonblocksuper.story.entity.BearThief;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;

/** The Bear Thief, threatening the turtle until someone beats him. */
final class BearFight extends Encounter {
    private static final double ROAM_SQUARED = 28 * 28;

    private final ServerBossEvent bar;
    private BearThief bear;

    BearFight(ServerLevel level, Identifier site, BlockPos middle) {
        super(level, site, middle);
        bar = new ServerBossEvent(Mth.createInsecureUUID(level.getRandom()),
                ModEntities.BEAR_THIEF.get().getDescription(), BossEvent.BossBarColor.RED,
                BossEvent.BossBarOverlay.PROGRESS);
    }

    @Override
    protected void stage() {
        if ((bear == null || bear.isRemoved()) && level.isPositionEntityTicking(middle)) {
            bear = ModEntities.BEAR_THIEF.get().create(level, EntitySpawnReason.EVENT);
            if (bear != null) {
                Vec3 spot = StorySites.standingSpot(level, middle.offset(3, 0, 2));
                float yaw = (float) Math.toDegrees(Math.atan2(3, -2));
                bear.snapTo(spot.x, spot.y, spot.z, yaw, 0);
                bear.setYBodyRot(yaw);
                bear.setYHeadRot(yaw);
                level.addFreshEntity(bear);
            }
        }
    }

    @Override
    protected void fight(List<ServerPlayer> participants) {
        // If something removed him, he is back with full health. That is a new fight, not a win.
        stage();
        if (bear == null || bear.isRemoved()) {
            return;
        }
        if (bear.isBeaten()) {
            bear.flee();
            succeed();
            return;
        }
        if (!bear.isFighting()) {
            bear.setFighting(true);
        }
        if (bear.distanceToSqr(middle.getCenter()) > ROAM_SQUARED) {
            Vec3 spot = StorySites.standingSpot(level, middle.offset(3, 0, 2));
            bear.teleportTo(spot.x, spot.y, spot.z);
        }
        bear.setTarget(participants.stream().filter(player -> !player.isCreative())
                .min((a, b) -> Double.compare(bear.distanceToSqr(a), bear.distanceToSqr(b))).orElse(null));
        bar.setProgress(bear.getHealth() / bear.getMaxHealth());
        participants.forEach(bar::addPlayer);
        new HashSet<>(bar.getPlayers()).stream().filter(player -> !participants.contains(player))
                .forEach(bar::removePlayer);
    }

    @Override
    protected void pause() {
        bar.removeAllPlayers();
        if (bear != null && bear.isFighting()) {
            bear.setFighting(false);
            bear.getNavigation().stop();
        }
    }

    @Override
    protected void end(boolean won) {
        bar.removeAllPlayers();
        // When won he is already running away and leaves by himself.
        if (!won && bear != null) {
            bear.discard();
        }
    }
}
