package com.alex2k.dragonblocksuper.item;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.block.ModBlocks;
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
            ITEMS.registerItem(
                    "capsule_storage_small",
                    CapsuleStorageItem::new,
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