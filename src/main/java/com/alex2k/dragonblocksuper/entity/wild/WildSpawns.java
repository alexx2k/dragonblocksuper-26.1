package com.alex2k.dragonblocksuper.entity.wild;

import com.alex2k.dragonblocksuper.entity.ModEntities;
import com.alex2k.dragonblocksuper.story.StorySites;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;

/**
 * Where wild creatures may appear. Each kind has its own small limit for an area. The dinosaurs come with their biome,
 * the others with {@link WildPatrols}.
 */
public final class WildSpawns {
    /** Quests are not interrupted by strangers. */
    private static final double SITE_DISTANCE = 48;
    private static final double PATROL_DISTANCE = 176;

    private WildSpawns() {
    }

    public static void register(RegisterSpawnPlacementsEvent event) {
        ModEntities.WILD.forEach((species, type) -> event.register(type.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (entity, level, reason, pos, random) -> canSpawn(species, entity, level, reason, pos, random),
                RegisterSpawnPlacementsEvent.Operation.REPLACE));
    }

    private static boolean canSpawn(WildCreature.Species species, EntityType<? extends Mob> type,
                                    ServerLevelAccessor level, EntitySpawnReason reason, BlockPos pos, RandomSource random) {
        if (species.hostile() && level.getDifficulty() == Difficulty.PEACEFUL
                || !Mob.checkMobSpawnRules(type, level, reason, pos, random)) {
            return false;
        }
        if (reason == EntitySpawnReason.CHUNK_GENERATION) {
            return hasRoom(level, pos);
        }
        if (reason != EntitySpawnReason.NATURAL) {
            return true;
        }
        // The dice first: the check after it looks at every creature around.
        int rarity = switch (species) {
            case TYRANNOSAUR -> 2;
            case GRAZER -> 10;
            default -> 5;
        };
        return random.nextInt(rarity) == 0 && isFree(species, level, pos);
    }

    /** Under open sky, away from the story and with few of its kind around. */
    static boolean isFree(WildCreature.Species species, ServerLevelAccessor level, BlockPos pos) {
        int most = switch (species) {
            case TYRANNOSAUR -> 1;
            case RAPTOR -> 5;
            case GRAZER -> 4;
            // A group may add up to three at once.
            case BANDIT, PATROL_ROBOT -> 2;
        };
        return level.canSeeSky(pos) && level.getFluidState(pos.below()).isEmpty() && hasRoom(level, pos)
                && StorySites.positions(level.getLevel().getServer()).values().stream()
                        .noneMatch(site -> site.closerThan(pos, SITE_DISTANCE))
                && level.getEntitiesOfClass(WildCreature.class, new AABB(pos).inflate(80, 48, 80),
                        other -> other.species() == species).size() < most;
    }

    static boolean nearCastle(ServerLevelAccessor level, BlockPos pos) {
        var castle = StorySites.positions(level.getLevel().getServer()).get(StorySites.CASTLE);
        return castle != null && castle.closerThan(pos, PATROL_DISTANCE);
    }

    /** Keeps them off the tops of towers and ledges, where they could only stand and stare. */
    private static boolean hasRoom(ServerLevelAccessor level, BlockPos pos) {
        int near = 0;
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI / 4 * i;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX() + (int) Math.round(Math.cos(angle) * 9),
                    pos.getZ() + (int) Math.round(Math.sin(angle) * 9));
            near += Math.abs(y - pos.getY()) <= 3 ? 1 : 0;
        }
        return near >= 5;
    }
}
