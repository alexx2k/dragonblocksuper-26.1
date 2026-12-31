package com.alex2k.dragonblocksuper.worldgen;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModStructures {
    public static final DeferredRegister<StructureType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, DragonBlockSuper.MODID);
    public static final DeferredHolder<StructureType<?>, StructureType<LevelGroundStructure>> LEVEL_GROUND =
            TYPES.register("level_ground", () -> () -> LevelGroundStructure.CODEC);

    private ModStructures() {
    }
}
