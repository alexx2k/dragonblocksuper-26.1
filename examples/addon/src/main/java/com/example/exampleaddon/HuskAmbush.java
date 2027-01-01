package com.example.exampleaddon;

import com.alex2k.dragonblocksuper.story.StorySites;
import com.alex2k.dragonblocksuper.story.encounter.Encounter;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

/** Three husks attack the camp. The mod decides when it starts, starts over and who gets credit. */
final class HuskAmbush extends Encounter {
    static final int HUSKS = 3;
    private static final int DISTANCE = 7;

    private final List<Mob> husks = new ArrayList<>();

    HuskAmbush(ServerLevel level, Identifier site, BlockPos middle) {
        super(level, site, middle);
    }

    @Override
    protected void fight(List<ServerPlayer> participants) {
        // No monsters can exist in Peaceful, and nobody should be stuck because of it.
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            succeed();
            return;
        }
        while (husks.size() < HUSKS) {
            husks.add(spawn(husks.size()));
        }
        int beaten = 0;
        for (int i = 0; i < HUSKS; i++) {
            Mob husk = husks.get(i);
            if (husk.isDeadOrDying()) {
                beaten++;
            } else if (husk.isRemoved()) {
                // Gone without being beaten, for example by a command.
                husks.set(i, spawn(i));
            } else if (husk.getTarget() == null) {
                husk.setTarget(participants.getFirst());
            }
        }
        setCount(beaten);
        if (beaten == HUSKS) {
            succeed();
        }
    }

    private Mob spawn(int index) {
        double angle = Math.PI * 2 * index / HUSKS;
        var spot = StorySites.standingSpot(level, middle.offset((int) Math.round(Math.cos(angle) * DISTANCE), 0,
                (int) Math.round(Math.sin(angle) * DISTANCE)));
        Mob husk = EntityType.HUSK.create(level, EntitySpawnReason.EVENT);
        husk.snapTo(spot.x, spot.y, spot.z, 0, 0);
        husk.setPersistenceRequired();
        level.addFreshEntity(husk);
        return husk;
    }

    /** Always clean up here. It also runs when everyone leaves and when the server stops. */
    @Override
    protected void end(boolean won) {
        husks.stream().filter(husk -> !husk.isDeadOrDying()).forEach(Entity::discard);
    }
}
