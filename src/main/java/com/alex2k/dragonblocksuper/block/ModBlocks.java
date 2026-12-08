package com.alex2k.dragonblocksuper.block;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import net.minecraft.world.level.block.SoundType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(DragonBlockSuper.MODID);

    public static final DeferredBlock<SaibamanPlantBlock> SAIBAMAN_PLANT = BLOCKS.registerBlock(
            "saibaman_plant", SaibamanPlantBlock::new,
            properties -> properties.noCollision().instabreak().sound(SoundType.CROP)
    );

    private ModBlocks() {
    }
}
