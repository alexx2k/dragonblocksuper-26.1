package com.alex2k.dragonblocksuper.worldgen;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.worldgen.StonyIslandShape.Feature;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Builds the part of the stony island that lies in one chunk: layered rock in terraces, rock towers, a green lake
 * hollow, old bones and a deserted camp. It also gives the land its own biome, which decides who lives there.
 */
public final class StonyIslandPiece extends StructurePiece {
    public static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME, id("stony_wastes"));
    private static final ResourceKey<LootTable> LOOT =
            ResourceKey.create(Registries.LOOT_TABLE, id("chests/dinosaur_island"));
    private static final int TOP = 130;
    /** From the bottom up, three blocks each, over and over. */
    private static final Block[] LAYERS = {Blocks.STONE, Blocks.ANDESITE, Blocks.STONE, Blocks.DRIPSTONE_BLOCK,
            Blocks.GRANITE, Blocks.STONE, Blocks.TUFF, Blocks.ANDESITE, Blocks.DRIPSTONE_BLOCK};

    private final long seed;
    private StonyIslandShape shape;

    public StonyIslandPiece(BlockPos middle, long seed) {
        super(ModStructures.STONY_ISLAND_PIECE.get(), 0, new BoundingBox(
                middle.getX() - StonyIslandShape.RADIUS, 30, middle.getZ() - StonyIslandShape.RADIUS,
                middle.getX() + StonyIslandShape.RADIUS, TOP, middle.getZ() + StonyIslandShape.RADIUS));
        this.seed = seed;
    }

    public StonyIslandPiece(CompoundTag tag) {
        super(ModStructures.STONY_ISLAND_PIECE.get(), tag);
        seed = tag.getLongOr("Seed", 0);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, path);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putLong("Seed", seed);
    }

    /** Several chunks can be built at once. */
    private synchronized StonyIslandShape shape(int sea) {
        if (shape == null) {
            shape = new StonyIslandShape(seed, boundingBox.minX() + StonyIslandShape.RADIUS,
                    boundingBox.minZ() + StonyIslandShape.RADIUS, sea);
        }
        return shape;
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                            RandomSource random, BoundingBox chunkBox, ChunkPos chunk, BlockPos reference) {
        int sea = generator.getSeaLevel();
        var island = shape(sea);
        setBiome(level, chunk, island);
        for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
            for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
                column(level, island, x, z, sea);
            }
        }
        for (var feature : island.features) {
            // The largest reaches seven blocks out.
            if (chunkBox.intersects(feature.x() - 8, feature.z() - 8, feature.x() + 8, feature.z() + 8)) {
                var spot = new BlockPos(feature.x(), island.ground(feature.x(), feature.z()), feature.z());
                switch (feature.kind()) {
                    case TREE -> tree(level, chunkBox, feature, spot);
                    case BONES -> bones(level, chunkBox, feature, spot, island);
                    case SKULL -> skull(level, chunkBox, feature, spot);
                    case CAMP -> camp(level, chunkBox, feature, spot, island, random);
                }
            }
        }
    }

    private static void setBiome(WorldGenLevel level, ChunkPos at, StonyIslandShape island) {
        var biome = level.registryAccess().lookupOrThrow(Registries.BIOME).get(BIOME);
        if (biome.isEmpty()) {
            return;
        }
        var chunk = level.getChunk(at.x(), at.z());
        chunk.fillBiomesFromNoise((x, y, z, sampler) ->
                island.inland(QuartPos.toBlock(x) + 2, QuartPos.toBlock(z) + 2) > -3 && QuartPos.toBlock(y) > 30
                        ? biome.get() : chunk.getNoiseBiome(x, y, z), Climate.empty());
    }

    private static void column(WorldGenLevel level, StonyIslandShape island, int x, int z, int sea) {
        if (island.inland(x, z) < -StonyIslandShape.RADIUS) {
            return;
        }
        int ground = island.ground(x, z);
        var pos = new BlockPos.MutableBlockPos();
        int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
        int slope = Math.max(Math.abs(island.ground(x + 1, z) - island.ground(x - 1, z)),
                Math.abs(island.ground(x, z + 1) - island.ground(x, z - 1)));
        for (int y = floor; y <= ground; y++) {
            int depth = ground - y;
            level.setBlock(pos.set(x, y, z), depth < 3 && slope < 4 ? cover(island, x, z, ground, depth, sea)
                    : layer(island, x, y, z), Block.UPDATE_CLIENTS);
        }
        boolean covered = false;
        for (var spire : island.spires) {
            double distance = Math.hypot(x - spire.x(), z - spire.z());
            if (distance > spire.radius() * 1.9) {
                continue;
            }
            for (int y = Math.min(ground, spire.bottom()) - 1; y <= spire.top(); y++) {
                double part = Mth.clamp((double) (y - spire.bottom()) / (spire.top() - spire.bottom()), 0, 1);
                if (distance <= spire.radiusAt(part) + island.wobble(x, y, z) * 0.9) {
                    level.setBlock(pos.set(x, y, z), layer(island, x, y, z), Block.UPDATE_CLIENTS);
                    covered |= y > ground;
                }
            }
        }
        if (!covered && ground >= sea && slope < 4) {
            plant(level, island, pos.set(x, ground + 1, z), level.getBlockState(pos.set(x, ground, z)));
        }
    }

    private static BlockState layer(StonyIslandShape island, int x, int y, int z) {
        double shift = island.wobble(x / 3, 0, z / 3) * 1.6;
        return LAYERS[Math.floorMod(Mth.floor((y + shift) / 3), LAYERS.length)].defaultBlockState();
    }

    private static BlockState cover(StonyIslandShape island, int x, int z, int ground, int depth, int sea) {
        double patch = island.patches(x, z);
        double lake = island.fromLake(x, z);
        if (lake < 1.15 && ground < sea) {
            return (patch > 0.2 ? Blocks.CLAY : Blocks.DIRT).defaultBlockState();
        }
        if (lake < 2.35 + patch * 0.3) {
            return (depth == 0 && ground >= sea - 1 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState();
        }
        if (island.inland(x, z) < 9 + patch * 3) {
            return depth == 2 ? Blocks.SANDSTONE.defaultBlockState()
                    : (patch > 0.45 ? Blocks.GRAVEL : Blocks.SAND).defaultBlockState();
        }
        if (depth > 0) {
            return layer(island, x, ground - depth, z);
        }
        return (patch > 0.5 ? Blocks.GRAVEL : patch > 0.15 ? Blocks.COARSE_DIRT : patch > -0.25 ? Blocks.STONE
                : patch > -0.5 ? Blocks.ANDESITE : Blocks.COARSE_DIRT).defaultBlockState();
    }

    private static void plant(WorldGenLevel level, StonyIslandShape island, BlockPos.MutableBlockPos above, BlockState soil) {
        int x = above.getX();
        int z = above.getZ();
        above.set(x, island.ground(x, z) + 1, z);
        if (!level.getBlockState(above).isAir()) {
            return;
        }
        int dice = RandomSource.create(Mth.getSeed(x, 0, z)).nextInt(100);
        Block plant = null;
        if (soil.is(Blocks.GRASS_BLOCK)) {
            plant = dice < 26 ? Blocks.SHORT_GRASS : dice < 44 ? Blocks.FERN : dice < 47 ? Blocks.BUSH : null;
        } else if (soil.is(Blocks.COARSE_DIRT)) {
            plant = dice < 9 ? Blocks.SHORT_DRY_GRASS : dice < 13 ? Blocks.TALL_DRY_GRASS : dice < 15 ? Blocks.DEAD_BUSH : null;
        } else if (soil.is(Blocks.SAND)) {
            plant = dice < 2 ? Blocks.DEAD_BUSH : null;
        }
        if (plant != null) {
            level.setBlock(above, plant.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static void put(WorldGenLevel level, BoundingBox box, BlockPos pos, BlockState state) {
        if (box.isInside(pos)) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
    }

    /** A tree fern: a bare, slightly bent trunk with fronds that hang at their tips. */
    private static void tree(WorldGenLevel level, BoundingBox box, Feature feature, BlockPos spot) {
        var random = RandomSource.create(feature.seed());
        int height = 5 + random.nextInt(4);
        var lean = Direction.from2DDataValue(random.nextInt(4));
        var trunk = spot;
        for (int i = 1; i <= height; i++) {
            if (i == height / 2 + 1) {
                trunk = trunk.relative(lean);
                put(level, box, trunk, Blocks.JUNGLE_LOG.defaultBlockState());
            }
            trunk = trunk.above();
            put(level, box, trunk, Blocks.JUNGLE_LOG.defaultBlockState());
        }
        var leaves = Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        put(level, box, trunk.above(), leaves);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                boolean straight = dx == 0 || dz == 0;
                int length = straight ? 4 : 3;
                for (int i = 1; i <= length; i++) {
                    int drop = i == length ? -1 : i == 1 ? 0 : straight && i == 2 ? 1 : 0;
                    put(level, box, trunk.offset(dx * i, drop, dz * i), leaves);
                }
            }
        }
    }

    /** The ribs of something large, half sunk in the ground. */
    private static void bones(WorldGenLevel level, BoundingBox box, Feature feature, BlockPos spot, StonyIslandShape island) {
        boolean alongX = (feature.seed() & 1) == 0;
        var along = alongX ? Direction.Axis.X : Direction.Axis.Z;
        var across = alongX ? Direction.Axis.Z : Direction.Axis.X;
        var spine = Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, along);
        var rib = Blocks.BONE_BLOCK.defaultBlockState();
        for (int i = -6; i <= 6; i++) {
            int size = Math.abs(i) > 4 ? 0 : i % 2 != 0 ? 0 : 3 - Math.abs(i) / 3;
            int top = 4 - Math.abs(i) / 3;
            put(level, box, place(spot, alongX, i, top, 0), spine);
            for (int side = -1; side <= 1 && size > 0; side += 2) {
                put(level, box, place(spot, alongX, i, top, side), rib.setValue(RotatedPillarBlock.AXIS, across));
                for (int y = top - 1; y > -2; y--) {
                    int out = y < 1 ? size - 1 : size;
                    put(level, box, place(spot, alongX, i, y, side * Math.max(2, out)), rib);
                }
            }
        }
    }

    private static BlockPos place(BlockPos spot, boolean alongX, int along, int up, int across) {
        return alongX ? spot.offset(along, up, across) : spot.offset(across, up, along);
    }

    private static void skull(WorldGenLevel level, BoundingBox box, Feature feature, BlockPos spot) {
        boolean alongX = (feature.seed() & 1) == 0;
        int front = (feature.seed() & 2) == 0 ? 1 : -1;
        var bone = Blocks.BONE_BLOCK.defaultBlockState();
        for (int i = -1; i <= 4; i++) {
            for (int side = -1; side <= 1; side++) {
                boolean snout = i > 1;
                put(level, box, place(spot, alongX, i * front, 1, side), snout && side == 0
                        ? Blocks.AIR.defaultBlockState() : bone);
                if (!(i == 1 && side != 0)) {
                    put(level, box, place(spot, alongX, i * front, 2, side), bone);
                }
                if (!snout) {
                    put(level, box, place(spot, alongX, i * front, 3, side), bone);
                }
            }
        }
    }

    /** Whoever came before left in a hurry. */
    private static void camp(WorldGenLevel level, BoundingBox box, Feature feature, BlockPos spot, StonyIslandShape island,
                             RandomSource random) {
        for (int x = -3; x <= 4; x++) {
            for (int z = -3; z <= 3; z++) {
                var at = spot.offset(x, 0, z);
                for (int y = 1; y <= 4; y++) {
                    put(level, box, at.above(y), Blocks.AIR.defaultBlockState());
                }
                put(level, box, at, (Math.floorMod(x * 7 + z * 5, 4) == 0 ? Blocks.GRAVEL : Blocks.COARSE_DIRT).defaultBlockState());
                put(level, box, at.below(), Blocks.STONE.defaultBlockState());
            }
        }
        for (int z = -2; z <= 1; z++) {
            for (int side = -1; side <= 1; side += 2) {
                // One corner of the canvas is torn off.
                if (z != 1 || side < 0) {
                    put(level, box, spot.offset(-1 + side * 2, 1, z), Blocks.WHITE_WOOL.defaultBlockState());
                }
                put(level, box, spot.offset(-1 + side, 2, z), Blocks.WHITE_WOOL.defaultBlockState());
            }
            put(level, box, spot.offset(-1, 3, z), Blocks.ORANGE_WOOL.defaultBlockState());
        }
        put(level, box, spot.offset(3, 1, 1), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        put(level, box, spot.offset(3, 1, -2), Blocks.CRAFTING_TABLE.defaultBlockState());
        var barrel = spot.offset(-1, 1, -2);
        if (box.isInside(barrel)) {
            level.setBlock(barrel, Blocks.BARREL.defaultBlockState(), Block.UPDATE_CLIENTS);
            RandomizableContainer.setBlockEntityLootTable(level, random, barrel, LOOT);
        }
    }
}
