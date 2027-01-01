package com.alex2k.dragonblocksuper.entity.wild;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.entity.ModEntities;
import com.alex2k.dragonblocksuper.entity.wild.WildCreature.Species;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.story.StorySites;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Bandits on dry land and Pilaf's robots around his castle. They walk the surface by day, where the game's own spawning
 * hardly ever puts anything because caves use up its monster limit, so they come in small groups of their own.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class WildPatrols {
    /** Data packs may add biomes. */
    private static final TagKey<Biome> BANDIT_LAND = TagKey.create(Registries.BIOME, StorySites.id("bandits"));
    // On average one attempt every 100 seconds for each player.
    private static final int INTERVAL = 400;
    private static final int CHANCE = 5;
    private static final int NEAREST = 30;
    private static final int FARTHEST = 60;

    private WildPatrols() {
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % INTERVAL == INTERVAL / 2
                && player.getRandom().nextInt(CHANCE) == 0) {
            visit(player);
        }
    }

    /** Tries one spot near the player. */
    static void visit(ServerPlayer player) {
        var level = player.level();
        if (level.dimension() != Level.OVERWORLD || player.isSpectator() || level.getDifficulty() == Difficulty.PEACEFUL
                || !level.getGameRules().get(GameRules.SPAWN_MOBS)
                || !player.getData(ModAttachments.CHARACTER_APPEARANCE).created()) {
            return;
        }
        var random = level.getRandom();
        double angle = random.nextDouble() * Math.PI * 2;
        double distance = NEAREST + random.nextDouble() * (FARTHEST - NEAREST);
        var around = BlockPos.containing(player.getX() + Math.cos(angle) * distance, 0, player.getZ() + Math.sin(angle) * distance);
        // The checks look a little past the group.
        if (!level.hasChunksAt(around.offset(-16, 0, -16), around.offset(16, 0, 16))) {
            return;
        }
        var spot = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, around);
        var species = WildSpawns.nearCastle(level, spot) ? Species.PATROL_ROBOT
                : level.getBiome(spot).is(BANDIT_LAND) ? Species.BANDIT : null;
        if (species == null || !WildSpawns.isFree(species, level, spot)) {
            return;
        }
        var type = ModEntities.WILD.get(species).get();
        for (int i = 1 + random.nextInt(3); i > 0; i--) {
            var at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    spot.offset(random.nextInt(7) - 3, 0, random.nextInt(7) - 3));
            if (Math.abs(at.getY() - spot.getY()) <= 3 && level.getBlockState(at.below()).isValidSpawn(level, at.below(), type)
                    && level.noCollision(type.getSpawnAABB(at.getX() + 0.5, at.getY(), at.getZ() + 0.5))) {
                type.spawn(level, at, EntitySpawnReason.PATROL);
            }
        }
    }
}
