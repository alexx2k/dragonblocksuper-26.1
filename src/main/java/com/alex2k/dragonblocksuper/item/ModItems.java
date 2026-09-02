package com.alex2k.dragonblocksuper.item;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.item.storage.CapsuleStorageItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {

    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(DragonBlockSuper.MODID);

    public static final DeferredItem<CapsuleStorageItem> CAPSULE_STORAGE_SMALL =
            ITEMS.registerItem(
                    "capsule_storage_small",
                    CapsuleStorageItem::new,
                    properties -> properties.stacksTo(1)
            );
}