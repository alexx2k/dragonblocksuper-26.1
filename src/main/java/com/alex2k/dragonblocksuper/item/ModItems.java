package com.alex2k.dragonblocksuper.item;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.block.ModBlocks;
import com.alex2k.dragonblocksuper.item.storage.CapsuleSize;
import com.alex2k.dragonblocksuper.item.storage.CapsuleStorageItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.component.TooltipDisplay;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {

    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(DragonBlockSuper.MODID);

    public static final DeferredItem<BlockItem> SAIBAMAN_SEED =
            ITEMS.registerItem(
                    "saibaman_seed",
                    properties -> new BlockItem(ModBlocks.SAIBAMAN_PLANT.get(), properties),
                    properties -> properties.useItemDescriptionPrefix()
            );

    public static final DeferredItem<CapsuleStorageItem> CAPSULE_STORAGE_SMALL =
            capsule("capsule_storage_small", CapsuleSize.SMALL);
    public static final DeferredItem<CapsuleStorageItem> CAPSULE_STORAGE_MEDIUM =
            capsule("capsule_storage_medium", CapsuleSize.MEDIUM);
    public static final DeferredItem<CapsuleStorageItem> CAPSULE_STORAGE_LARGE =
            capsule("capsule_storage_large", CapsuleSize.LARGE);

    private static DeferredItem<CapsuleStorageItem> capsule(String name, CapsuleSize size) {
        return ITEMS.registerItem(
                name,
                properties -> new CapsuleStorageItem(properties, size),
                properties -> properties
                        .stacksTo(1)
                        .component(
                                DataComponents.TOOLTIP_DISPLAY,
                                TooltipDisplay.DEFAULT.withHidden(
                                        DataComponents.CONTAINER,
                                        true
                                )
                        )
        );
    }

}
