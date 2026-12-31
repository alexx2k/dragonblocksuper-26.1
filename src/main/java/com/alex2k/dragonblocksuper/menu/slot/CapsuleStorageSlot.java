package com.alex2k.dragonblocksuper.menu.slot;

import com.alex2k.dragonblocksuper.item.storage.CapsuleStorageItem;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class CapsuleStorageSlot extends Slot {

    public CapsuleStorageSlot(
            Container container,
            int slot,
            int x,
            int y
    ) {
        super(container, slot, x, y);
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return !(stack.getItem() instanceof CapsuleStorageItem);
    }
}