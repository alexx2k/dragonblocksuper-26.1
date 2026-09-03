package com.alex2k.dragonblocksuper.item;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.item.storage.CapsuleStorageItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.TooltipDisplay;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {

    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(DragonBlockSuper.MODID);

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

    public static final DeferredItem<Item> KI_PROJECTILE_DISPLAY =
            ITEMS.registerSimpleItem("ki_projectile_display");
}