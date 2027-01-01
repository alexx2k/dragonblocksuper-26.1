package com.alex2k.dragonblocksuper.worldgen;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/** A whole island raised out of deep, open sea. {@link StonyIslandPiece} builds it. */
public final class StonyIslandStructure extends Structure {
    public static final MapCodec<StonyIslandStructure> CODEC = simpleCodec(StonyIslandStructure::new);
    /** The sea floor has to lie at least this far down all around, so the island never joins other land. */
    private static final int DEPTH = 7;

    private StonyIslandStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int sea = context.chunkGenerator().getSeaLevel();
        var middle = context.chunkPos().getMiddleBlockPosition(sea);
        // Cheap, and turns down nearly every place before the slow look at the sea floor.
        var biome = context.biomeSource().getNoiseBiome(QuartPos.fromBlock(middle.getX()), QuartPos.fromBlock(sea),
                QuartPos.fromBlock(middle.getZ()), context.randomState().sampler());
        if (!context.validBiome().test(biome)) {
            return Optional.empty();
        }
        for (int i = 0; i < 24; i++) {
            double angle = Math.PI * 2 * i / 12;
            int distance = i < 12 ? StonyIslandShape.RADIUS : StonyIslandShape.RADIUS / 2;
            int height = context.chunkGenerator().getBaseHeight(
                    middle.getX() + (int) (Math.cos(angle) * distance), middle.getZ() + (int) (Math.sin(angle) * distance),
                    Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
            if (height > sea - DEPTH) {
                return Optional.empty();
            }
        }
        long seed = context.random().nextLong();
        return Optional.of(new GenerationStub(middle, builder -> builder.addPiece(new StonyIslandPiece(middle, seed))));
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.STONY_ISLAND.get();
    }
}
