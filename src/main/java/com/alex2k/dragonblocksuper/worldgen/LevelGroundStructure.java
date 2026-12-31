package com.alex2k.dragonblocksuper.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.DimensionPadding;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;

/** One large piece that only generates on dry, fairly level ground. Vanilla's own jigsaw type takes any slope. */
public final class LevelGroundStructure extends Structure {
    public static final MapCodec<LevelGroundStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(structure -> structure.pool),
            Codec.intRange(1, 64).fieldOf("radius").forGetter(structure -> structure.radius),
            Codec.intRange(0, 64).fieldOf("max_slope").forGetter(structure -> structure.maxSlope)
    ).apply(instance, LevelGroundStructure::new));

    private final Holder<StructureTemplatePool> pool;
    private final int radius;
    private final int maxSlope;

    private LevelGroundStructure(StructureSettings settings, Holder<StructureTemplatePool> pool, int radius, int maxSlope) {
        super(settings);
        this.pool = pool;
        this.radius = radius;
        this.maxSlope = maxSlope;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        var corner = new BlockPos(context.chunkPos().getMinBlockX(), 0, context.chunkPos().getMinBlockZ());
        // The piece may turn any way around its corner, so it is measured where it ends up.
        return JigsawPlacement.addPieces(context, pool, Optional.empty(), 1, corner, false,
                Optional.of(Heightmap.Types.WORLD_SURFACE_WG), new JigsawStructure.MaxDistance(80), PoolAliasLookup.EMPTY,
                DimensionPadding.ZERO, LiquidSettings.IGNORE_WATERLOGGING).filter(stub -> isLevel(context, stub.position()));
    }

    private boolean isLevel(GenerationContext context, BlockPos middle) {
        int high = Integer.MIN_VALUE, low = Integer.MAX_VALUE;
        for (int x = -radius; x <= radius; x += radius) {
            for (int z = -radius; z <= radius; z += radius) {
                // The sea floor, so that water counts as a drop.
                int height = context.chunkGenerator().getBaseHeight(middle.getX() + x, middle.getZ() + z,
                        Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
                high = Math.max(high, height);
                low = Math.min(low, height);
            }
        }
        return high - low <= maxSlope && low >= context.chunkGenerator().getSeaLevel();
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.LEVEL_GROUND.get();
    }
}
