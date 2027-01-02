package com.alex2k.dragonblocksuper.story;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.templatesystem.JigsawReplacementProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.AABB;

/**
 * The buildings of the story sites. Each comes from structure files made by tools/structures and is settled into
 * level natural ground. They are only ever built where no player has been near, so nothing a player made is touched.
 */
final class Landmarks {
    /** How far apart sites are, unless one belongs next to the other. */
    private static final int SPACING = 140;
    /** Around a building, the ground eases back to its natural height over this many blocks. */
    private static final int MARGIN = 9;
    private static final int LOAD_TIMEOUT = 400;
    /** Placing without telling neighbours, as world generation does. */
    private static final int QUIETLY = Block.UPDATE_CLIENTS;

    /** One structure file, and where its lowest corner goes, in blocks from the middle of the site. */
    private record Piece(Identifier file, int x, int y, int z) {
        static Piece of(String path, int x, int y, int z) {
            return new Piece(StorySites.id(path), x, y, z);
        }
    }

    /** The level ground a site needs, in blocks from its middle, and what stands on it. */
    private record Plan(int minX, int minZ, int maxX, int maxZ, List<Piece> pieces) {
    }

    private record Search(BlockPos middle, long started, Set<ChunkPos> chunks) {
    }

    private static final Map<Identifier, Plan> PLANS = Map.ofEntries(
            Map.entry(StorySites.CAMP, new Plan(-12, -20, 13, 9, List.of(Piece.of("gohan_house", -11, -2, -19)))),
            Map.entry(StorySites.HOUSE, new Plan(-15, -15, 15, 15, List.of(Piece.of("kame_house", -15, -4, -15)))),
            // Only when there is no village within reach. The houses are the game's own.
            Map.entry(StorySites.VILLAGE, new Plan(-16, -16, 16, 16, List.of(
                    vanilla("town_centers/plains_fountain_01", -4, 7), vanilla("houses/plains_small_house_1", -13, -13),
                    vanilla("houses/plains_small_house_3", 6, -13), vanilla("houses/plains_small_house_4", -15, 2),
                    vanilla("houses/plains_small_farm_1", 7, 3)))),
            Map.entry(StorySites.OOLONG_HOUSE, new Plan(-8, -15, 8, 6, List.of(Piece.of("oolong_house", -8, -2, -15)))),
            Map.entry(StorySites.HIDEOUT, new Plan(-15, -24, 15, 10, List.of(Piece.of("yamcha_hideout", -16, -3, -26)))),
            Map.entry(StorySites.MOUNTAIN, new Plan(-20, -44, 20, 9, List.of(Piece.of("fire_mountain", -21, -3, -45)))),
            Map.entry(StorySites.RUINS, new Plan(-18, -42, 18, 9, List.of(Piece.of("fire_mountain_ruins", -19, -3, -43)))),
            Map.entry(StorySites.CASTLE, new Plan(-22, -35, 22, 27, List.of(
                    Piece.of("pilaf_castle", -23, -3, -20), Piece.of("capsule_house", 7, -2, -34)))),
            Map.entry(StorySites.TRAINING_ISLAND, new Plan(-40, -42, 40, 42, List.of(
                    Piece.of("training_island", -40, -4, -41)))),
            Map.entry(StorySites.PAPAYA_ISLAND, new Plan(-34, -74, 34, 24, List.of(
                    Piece.of("papaya_island", -33, -4, -73)))));

    /** These stand in the sea, on sandstone that reaches down to its floor. */
    /** Searches for an island's place that insist on open sea, before the shore or a lake will do. */
    private static final int OPEN_SEA_TRIES = 48;
    /** How far islands stay away from ocean monuments. */
    private static final int MONUMENT_CHUNKS = 8;
    private static final Set<Identifier> ISLANDS = Set.of(StorySites.HOUSE, StorySites.TRAINING_ISLAND,
            StorySites.PAPAYA_ISLAND);

    // Forgotten when the server stops.
    private static final Map<Identifier, Search> SEARCHES = new HashMap<>();
    private static final Set<BlockPos> VILLAGES = new HashSet<>();

    private Landmarks() {
    }

    private static Piece vanilla(String path, int x, int z) {
        return new Piece(Identifier.withDefaultNamespace("village/plains/" + path), x, -1, z);
    }

    static boolean pending(Identifier id) {
        return SEARCHES.containsKey(id);
    }

    static void clear() {
        SEARCHES.clear();
        VILLAGES.clear();
    }

    static boolean builtSite(Identifier id) {
        return PLANS.containsKey(id);
    }

    // Choosing a place

    /** Starts loading the nearest vanilla village. Its bell and a clearing beside it are looked for once it is in. */
    static boolean requestVillage(ServerLevel level, Identifier id, BlockPos from) {
        BlockPos village = level.findNearestMapStructure(StructureTags.VILLAGE, from, 2, false);
        if (village == null || village.distSqr(new BlockPos(from.getX(), village.getY(), from.getZ())) > 900 * 900
                || !level.getWorldBorder().isWithinBounds(village)) {
            return false;
        }
        VILLAGES.add(village);
        load(level, id, village, village.getX() - 40, village.getZ() - 40, village.getX() + 40, village.getZ() + 40);
        return true;
    }

    private static BlockPos villageClearing(ServerLevel level, BlockPos village) {
        BlockPos bell = level.getPoiManager().findClosest(type -> type.is(PoiTypes.MEETING),
                village, 48, PoiManager.Occupancy.ANY).orElse(village);
        for (int distance = 6; distance <= 30; distance += 6) {
            for (var direction : Direction.Plane.HORIZONTAL) {
                var target = bell.relative(direction, distance);
                // Only what is loaded, so that looking never holds the server up.
                if (level.getChunkSource().getChunkNow(target.getX() - 4 >> 4, target.getZ() - 4 >> 4) == null
                        || level.getChunkSource().getChunkNow(target.getX() + 4 >> 4, target.getZ() + 4 >> 4) == null
                        || level.getChunkSource().getChunkNow(target.getX() - 4 >> 4, target.getZ() + 4 >> 4) == null
                        || level.getChunkSource().getChunkNow(target.getX() + 4 >> 4, target.getZ() - 4 >> 4) == null) {
                    continue;
                }
                var spot = StorySites.surface(level, target.getX(), target.getZ());
                if (StorySites.isClear(level, spot, 1)) {
                    return spot;
                }
            }
        }
        return null;
    }

    /** Whether a place is inside the world border and apart from every other site. */
    static boolean isApart(ServerLevel level, StorySites.Site site, BlockPos at, Map<Identifier, BlockPos> others) {
        var plan = PLANS.get(site.id());
        return level.getWorldBorder().isWithinBounds(at.offset(plan.minX() - MARGIN, 0, plan.minZ() - MARGIN))
                && level.getWorldBorder().isWithinBounds(at.offset(plan.maxX() + MARGIN, 0, plan.maxZ() + MARGIN))
                && others.entrySet().stream().noneMatch(other -> {
                    boolean neighbour = site.near().filter(other.getKey()::equals).isPresent();
                    int apart = neighbour ? Math.min(SPACING, site.minDistance()) : SPACING;
                    return Mth.lengthSquared(other.getValue().getX() - at.getX(), other.getValue().getZ() - at.getZ())
                            < apart * apart;
                });
    }

    static boolean isIsland(Identifier id) {
        return ISLANDS.contains(id);
    }

    /** Starts loading one place if it looks suitable. Rejecting a place loads nothing, so several can be asked for. */
    static boolean request(ServerLevel level, StorySites.Site site, int x, int z, int tries,
                           Map<Identifier, BlockPos> others) {
        Identifier id = site.id();
        var at = new BlockPos(x, level.getSeaLevel(), z);
        if (!isApart(level, site, at, others)) {
            return false;
        }
        // Reject poor candidates from biome noise before asking for any new chunks. Keep an
        // ocean fallback for worlds where there is no mainland to put a courtyard on.
        var generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        var biome = generator.getBiomeSource().getNoiseBiome(x >> 2, at.getY() >> 2, z >> 2, random.sampler());
        boolean island = ISLANDS.contains(id);
        if (tries <= 30 && !island && (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER))) {
            return false;
        }
        if (tries <= (island ? OPEN_SEA_TRIES : 24) && (island && !biome.is(BiomeTags.IS_OCEAN)
                || id.equals(StorySites.HIDEOUT) && !biome.is(Biomes.DESERT)
                && !biome.is(BiomeTags.IS_BADLANDS) && !biome.is(BiomeTags.IS_SAVANNA)
                || id.equals(StorySites.MOUNTAIN) && !biome.is(BiomeTags.IS_MOUNTAIN) && !biome.is(Biomes.DESERT)
                && !biome.is(BiomeTags.IS_SAVANNA))) {
            return false;
        }
        if (tries <= 50 && (id.equals(StorySites.HIDEOUT) || id.equals(StorySites.MOUNTAIN)) && biome.is(BiomeTags.IS_JUNGLE)) {
            return false;
        }
        var plan = PLANS.get(id);
        if (island && tries <= OPEN_SEA_TRIES) {
            // Guardians would hunt swimmers. This covers every spot a monument could be at, without loading anything.
            var monuments = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).getOrThrow(BuiltinStructureSets.OCEAN_MONUMENTS);
            if (level.getChunkSource().getGeneratorState().hasStructureChunkInRange(monuments, x >> 4, z >> 4, MONUMENT_CHUNKS)) {
                return false;
            }
            // Open sea under all of it, not just its middle.
            for (int i = 0; i < 9; i++) {
                if (!generator.getBiomeSource().getNoiseBiome(x + Mth.lerpInt(i % 3 / 2F, plan.minX(), plan.maxX()) >> 2,
                        at.getY() >> 2, z + Mth.lerpInt(i / 3 / 2F, plan.minZ(), plan.maxZ()) >> 2, random.sampler())
                        .is(BiomeTags.IS_OCEAN)) {
                    return false;
                }
            }
        }
        if (!island && tries <= 30) {
            // Nine points across it, to pass over water and steep hills.
            int high = Integer.MIN_VALUE, low = Integer.MAX_VALUE;
            for (int i = 0; i < 9; i++) {
                int height = generator.getBaseHeight(x + Mth.lerpInt(i % 3 / 2F, plan.minX(), plan.maxX()),
                        z + Mth.lerpInt(i / 3 / 2F, plan.minZ(), plan.maxZ()),
                        Heightmap.Types.OCEAN_FLOOR_WG, level, random);
                high = Math.max(high, height);
                low = Math.min(low, height);
            }
            if (high - low > unevenness(tries)
                    || low < level.getSeaLevel() && generator.getSeaLevel() > level.getMinY()) {
                return false;
            }
        }
        load(level, id, at, x + plan.minX() - MARGIN, z + plan.minZ() - MARGIN,
                x + plan.maxX() + MARGIN, z + plan.maxZ() + MARGIN);
        return true;
    }

    /** Vanilla's temporary spawn-area load tickets expire on their own, including after logout. */
    private static void load(ServerLevel level, Identifier id, BlockPos middle, int x0, int z0, int x1, int z1) {
        var chunks = new HashSet<ChunkPos>();
        for (int x = x0 >> 4; x <= x1 >> 4; x++) {
            for (int z = z0 >> 4; z <= z1 >> 4; z++) {
                chunks.add(new ChunkPos(x, z));
            }
        }
        SEARCHES.put(id, new Search(middle, level.getGameTime(), chunks));
        for (ChunkPos pos : chunks) {
            level.getChunkSource().addTicketAndLoadWithRadius(TicketType.PLAYER_SPAWN, pos, 0);
        }
    }

    private static int unevenness(int tries) {
        return tries < 10 ? 5 : tries <= 30 ? 9 : 16;
    }

    static BlockPos poll(ServerLevel level, Identifier id, int tries) {
        Search search = SEARCHES.get(id);
        if (level.getGameTime() - search.started() > LOAD_TIMEOUT) {
            SEARCHES.remove(id);
            return null;
        }
        boolean ready = true;
        for (var pos : search.chunks()) {
            ready &= level.getChunkSource().getChunkNow(pos.x(), pos.z()) != null;
        }
        if (!ready) {
            // A ticket lasts a second once its own chunk is in. Renewed, the first chunk waits for the last.
            for (var pos : search.chunks()) {
                level.getChunkSource().addTicketWithRadius(TicketType.PLAYER_SPAWN, pos, 0);
            }
            return null;
        }
        SEARCHES.remove(id);
        if (VILLAGES.remove(search.middle())) {
            return villageClearing(level, search.middle());
        }
        int x = search.middle().getX();
        int z = search.middle().getZ();
        if (!isUntouched(level, search.chunks(), PLANS.get(id), x, z)) {
            // Nothing is built here. Late in the search, clear ground will do as it is.
            BlockPos spot = StorySites.surface(level, x, z);
            return tries > 40 && StorySites.isClear(level, spot, 1) ? spot : null;
        }
        return ISLANDS.contains(id) ? buildIsland(level, PLANS.get(id), x, z, tries) : build(level, PLANS.get(id), x, z, tries);
    }

    /** Whether no player has ever been near, and no village or other building of the game stands in the way. */
    private static boolean isUntouched(ServerLevel level, Set<ChunkPos> chunks, Plan plan, int x, int z) {
        for (var pos : chunks) {
            if (level.getChunkSource().getChunkNow(pos.x(), pos.z()).getInhabitedTime() > 0) {
                return false;
            }
            for (var start : level.structureManager().startsForStructure(pos,
                    structure -> structure.step() == GenerationStep.Decoration.SURFACE_STRUCTURES)) {
                for (var piece : start.getPieces()) {
                    if (piece.getBoundingBox().intersects(x + plan.minX() - MARGIN, z + plan.minZ() - MARGIN,
                            x + plan.maxX() + MARGIN, z + plan.maxZ() + MARGIN)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    // Building

    /** Levels the ground, eases its edges into the land around and puts the pieces on it. */
    private static BlockPos build(ServerLevel level, Plan plan, int x, int z, int tries) {
        var heights = new ArrayList<Integer>();
        for (int dx = plan.minX(); dx <= plan.maxX(); dx += 2) {
            for (int dz = plan.minZ(); dz <= plan.maxZ(); dz += 2) {
                int ground = ground(level, x + dx, z + dz);
                if (!level.getFluidState(new BlockPos(x + dx, ground + 1, z + dz)).isEmpty() && tries <= 30) {
                    return null;
                }
                heights.add(ground);
            }
        }
        heights.sort(null);
        int target = heights.get(heights.size() / 2);
        if (heights.getLast() - heights.getFirst() > unevenness(tries) + 2 || target > level.getMaxY() - 64
                || target < level.getMinY() + 8) {
            return null;
        }
        target = Math.max(target, level.getSeaLevel());
        for (int dx = plan.minX() - MARGIN; dx <= plan.maxX() + MARGIN; dx++) {
            for (int dz = plan.minZ() - MARGIN; dz <= plan.maxZ() + MARGIN; dz++) {
                // Rounded corners, so the edge does not read as a square.
                int outX = Math.max(Math.max(plan.minX() + 4 - dx, dx - plan.maxX() + 4), 0);
                int outZ = Math.max(Math.max(plan.minZ() + 4 - dz, dz - plan.maxZ() + 4), 0);
                // A slow wave along it keeps the edge ragged too.
                double wave = Mth.sin((x + dx) * 0.42F) + Mth.sin((z + dz) * 0.37F) + Mth.sin((x + dx + z + dz) * 0.23F);
                double out = Math.sqrt(outX * outX + outZ * outZ) - 4 + wave * 0.9;
                if (out < MARGIN) {
                    ease(level, x + dx, z + dz, target, Mth.clamp(out / (MARGIN - 1), 0, 1));
                }
            }
        }
        var middle = new BlockPos(x, target + 1, z);
        plan.pieces().forEach(piece -> place(level, middle, piece));
        // Plants built over drop as items, and an animal may be left inside a wall.
        var area = AABB.encapsulatingFullBlocks(middle.offset(plan.minX() - MARGIN, -8, plan.minZ() - MARGIN),
                middle.offset(plan.maxX() + MARGIN, 40, plan.maxZ() + MARGIN));
        level.getEntitiesOfClass(ItemEntity.class, area).forEach(Entity::discard);
        level.getEntitiesOfClass(Mob.class, area, mob -> !level.noCollision(mob)).forEach(Entity::discard);
        return middle;
    }

    private static void place(ServerLevel level, BlockPos middle, Piece piece) {
        var template = level.getStructureManager().get(piece.file()).orElse(null);
        if (template == null) {
            DragonBlockSuper.LOGGER.error("The structure {} is missing", piece.file());
            return;
        }
        var corner = middle.offset(piece.x(), piece.y(), piece.z());
        // Without this, slabs and fences placed into the sea would hold water.
        var settings = new StructurePlaceSettings().setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING)
                .addProcessor(JigsawReplacementProcessor.INSTANCE);
        template.placeInWorld(level, corner, corner, settings, level.getRandom(), QUIETLY);
    }

    private static boolean isPlant(BlockState state) {
        return state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) || state.is(Blocks.BAMBOO)
                || state.is(Blocks.CACTUS) || state.is(Blocks.MANGROVE_ROOTS) || state.is(Blocks.PUMPKIN)
                || state.is(Blocks.MELON) || state.is(Blocks.BROWN_MUSHROOM_BLOCK)
                || state.is(Blocks.RED_MUSHROOM_BLOCK) || state.is(Blocks.MUSHROOM_STEM);
    }

    /** The highest block of the ground itself, under trees, plants, snow and water. */
    private static int ground(ServerLevel level, int x, int z) {
        var pos = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
        while (pos.getY() > level.getMinY()) {
            BlockState state = level.getBlockState(pos);
            if (!state.canBeReplaced() && !isPlant(state) && !state.getCollisionShape(level, pos).isEmpty()) {
                break;
            }
            pos.move(Direction.DOWN);
        }
        return pos.getY();
    }

    /** Brings one column to the wanted height. At share 0 that is the site's, at share 1 it stays as it was. */
    private static void ease(ServerLevel level, int x, int z, int wanted, double share) {
        int ground = ground(level, x, z);
        var pos = new BlockPos.MutableBlockPos(x, ground + 1, z);
        if (share > 0 && !level.getFluidState(pos).isEmpty()) {
            return;
        }
        int height = Math.round((float) Mth.lerp(Mth.smoothstep(share), wanted, ground));
        BlockState top = level.getBlockState(pos.setY(ground));
        BlockState under = level.getBlockState(pos.setY(ground - 1));
        if (under.isAir() || !under.isCollisionShapeFullBlock(level, pos) || !under.getFluidState().isEmpty()) {
            under = top.is(BlockTags.DIRT) ? Blocks.DIRT.defaultBlockState() : top;
        }
        int highest = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        // Trees and plants go where something will stand. On the slopes only what the ground leaves hanging goes.
        boolean clears = share < 0.5 || height != ground;
        for (int y = highest; y > height; y--) {
            BlockState state = level.getBlockState(pos.setY(y));
            boolean tuft = height == ground && y <= ground + 2 && !isPlant(state)
                    && state.getCollisionShape(level, pos).isEmpty();
            if (!state.isAir() && !tuft && (y <= ground || clears)) {
                // Leaves next to a felled trunk are told, so that they wither like any others.
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), state.is(BlockTags.LOGS) ? Block.UPDATE_ALL : QUIETLY);
            }
        }
        for (int y = ground; y < height; y++) {
            level.setBlock(pos.setY(y), under, QUIETLY);
        }
        if (height != ground) {
            level.setBlock(pos.setY(height), top, QUIETLY);
            if (top.is(Blocks.GRASS_BLOCK) && level.getRandom().nextInt(4) == 0) {
                level.setBlock(pos.setY(height + 1), Blocks.SHORT_GRASS.defaultBlockState(), QUIETLY);
            }
        }
    }

    /** An island stands in the sea: no levelling, but its sandstone is carried down to the sea floor. */
    private static BlockPos buildIsland(ServerLevel level, Plan plan, int x, int z, int tries) {
        int high = level.getMinY(), low = level.getMaxY();
        for (int dx = plan.minX(); dx <= plan.maxX(); dx++) {
            for (int dz = plan.minZ(); dz <= plan.maxZ(); dz++) {
                int height = level.getHeight(Heightmap.Types.WORLD_SURFACE, x + dx, z + dz);
                high = Math.max(high, height);
                low = Math.min(low, height);
            }
        }
        if (high > level.getMaxY() - 32 || low <= level.getMinY() || high - low > 8
                || tries <= OPEN_SEA_TRIES && high > level.getSeaLevel() + 1) {
            return null;
        }
        var middle = new BlockPos(x, high + 1, z);
        var piece = plan.pieces().getFirst();
        place(level, middle, piece);
        for (int dx = plan.minX(); dx <= plan.maxX(); dx++) {
            for (int dz = plan.minZ(); dz <= plan.maxZ(); dz++) {
                var pos = middle.offset(dx, piece.y(), dz).mutable();
                if (!level.getBlockState(pos).is(Blocks.SANDSTONE)) {
                    continue;
                }
                while (pos.move(Direction.DOWN).getY() > level.getMinY() && level.getBlockState(pos).canBeReplaced()) {
                    level.setBlock(pos, Blocks.SANDSTONE.defaultBlockState(), QUIETLY);
                }
            }
        }
        return middle;
    }
}
