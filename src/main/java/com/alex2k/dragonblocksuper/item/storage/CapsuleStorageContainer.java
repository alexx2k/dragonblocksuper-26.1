package com.alex2k.dragonblocksuper.item.storage;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

public class CapsuleStorageContainer extends SimpleContainer {

    private final ItemStack stack;

    public CapsuleStorageContainer(ItemStack stack, CapsuleSize size) {
        super(size.slots());

        this.stack = stack;

        ItemContainerContents contents =
                stack.getOrDefault(
                        DataComponents.CONTAINER,
                        ItemContainerContents.EMPTY
                );

        contents.copyInto(this.getItems());
    }

    /** The capsule these contents are written to. */
    public ItemStack stack() {
        return this.stack;
    }

    @Override
    public void setChanged() {
        super.setChanged();

        this.stack.set(
                DataComponents.CONTAINER,
                ItemContainerContents.fromItems(this.getItems())
        );
    }
}