package com.alex2k.dragonblocksuper.worldgen;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModStructures {
    public static final DeferredRegister<StructureType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, DragonBlockSuper.MODID);
    public static final DeferredHolder<StructureType<?>, StructureType<LevelGroundStructure>> LEVEL_GROUND =
            TYPES.register("level_ground", () -> () -> LevelGroundStructure.CODEC);

    public static final DeferredHolder<StructureType<?>, StructureType<StonyIslandStructure>> STONY_ISLAND =
            TYPES.register("stony_island", () -> () -> StonyIslandStructure.CODEC);

    public static final DeferredRegister<StructurePieceType> PIECES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, DragonBlockSuper.MODID);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> STONY_ISLAND_PIECE =
            PIECES.register("stony_island", () -> (StructurePieceType.ContextlessType) StonyIslandPiece::new);

    private ModStructures() {
    }
}
