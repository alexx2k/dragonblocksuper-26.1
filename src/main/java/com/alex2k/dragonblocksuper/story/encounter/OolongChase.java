package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.story.StorySites;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Each new contact counts once, with a brief head start before the next catch. */
final class OolongChase extends ArenaFight {
    private Identifier home;
    private int caughtAt = -40;
    private boolean touching;

    private final String hint;
    private final String caught;

    OolongChase(ServerLevel level, Identifier site, BlockPos middle) {
        this(level, site, middle, CharacterKind.OOLONG, "oolong_chase", "oolong", "chase", "caught");
    }

    OolongChase(ServerLevel level, Identifier site, BlockPos middle, CharacterKind kind, String encounter, String quest,
                String hint, String caught) {
        super(level, site, middle, kind, encounter, quest, 0);
        this.hint = hint;
        this.caught = caught;
    }

    @Override
    protected void stage() {
        if (running) {
            super.stage();
        }
    }

    /** Whoever runs away is not also standing about on the island. */
    @Override
    protected void enter() {
        StorySites.setOnStage(this, StorySites.TRAINING_ISLAND, boss.npcId(), true);
        home = boss.npcId();
    }

    @Override
    protected void left() {
        if (home != null) {
            StorySites.setOnStage(this, StorySites.TRAINING_ISLAND, home, false);
        }
    }

    @Override
    protected boolean acceptHit(float damage, boolean weak) {
        if (ticks - caughtAt < 25 || count() >= 3) {
            return false;
        }
        caughtAt = ticks;
        setCount(count() + 1);
        boss.getNavigation().stop();
        if (count() == 3) {
            boss.play(caught);
        }
        return true;
    }

    @Override
    protected void act(List<ServerPlayer> players, ServerPlayer closest) {
        if (ticks == 0) {
            hint(players, hint);
            boss.setGlowingTag(true);
        }
        if (count() >= 3) {
            if (ticks - caughtAt >= 35) {
                succeed();
            }
            return;
        }
        boolean near = closest.distanceToSqr(boss) <= 1.15 * 1.15;
        if (near && !touching) {
            hit(closest, 1, false);
        }
        touching = near;
        if (ticks >= 1200) {
            boss.getNavigation().stop();
        } else if (ticks % 12 == 0 && count() < 3) {
            Vec3 away = aim(closest).scale(-6);
            Vec3 destination = boss.position().add(away);
            Vec3 fromCenter = destination.subtract(middle.getBottomCenter());
            if (fromCenter.horizontalDistanceSqr() > 8 * 8) {
                destination = middle.getBottomCenter().add(-away.z, 0, away.x);
            }
            Vec3 spot = StorySites.standingSpot(level, BlockPos.containing(destination));
            boss.getNavigation().moveTo(spot.x, spot.y, spot.z, 0, ticks - caughtAt < 24 ? 1.5 : 0.85);
        }
    }
}
