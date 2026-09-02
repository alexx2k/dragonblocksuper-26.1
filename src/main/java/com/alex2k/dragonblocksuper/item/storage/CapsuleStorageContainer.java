package com.alex2k.dragonblocksuper.item.storage;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

public class CapsuleStorageContainer extends SimpleContainer {

    public static final int SIZE = 9;

    private final ItemStack stack;

    public CapsuleStorageContainer(ItemStack stack) {
        super(SIZE);

        this.stack = stack;

        ItemContainerContents contents =
                stack.getOrDefault(
                        DataComponents.CONTAINER,
                        ItemContainerContents.EMPTY
                );

        contents.copyInto(this.getItems());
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