package com.alex2k.dragonblocksuper.menu;

import com.alex2k.dragonblocksuper.item.storage.CapsuleStorageContainer;
import com.alex2k.dragonblocksuper.menu.slot.CapsuleStorageSlot;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class CapsuleStorageMenu extends AbstractContainerMenu {

    private static final int CAPSULE_SLOT_COUNT = 9;

    private static final int PLAYER_INVENTORY_START = 9;
    private static final int PLAYER_INVENTORY_END = 36;

    private static final int HOTBAR_START = 36;
    private static final int HOTBAR_END = 45;

    private final CapsuleStorageContainer capsuleContainer;


    private void addCapsuleSlots(CapsuleStorageContainer container) {
        int left = 62;
        int top = 17;

        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 3; x++) {
                int slot = x + y * 3;

                this.addSlot(
                        new CapsuleStorageSlot(
                                container,
                                slot,
                                left + x * 18,
                                top + y * 18
                        )
                );
            }
        }
    }

    public CapsuleStorageMenu(
            int containerId,
            Inventory playerInventory
    ) {
        this(
                containerId,
                playerInventory,
                new CapsuleStorageContainer(ItemStack.EMPTY)
        );
    }

    public CapsuleStorageMenu(
            int containerId,
            Inventory playerInventory,
            CapsuleStorageContainer capsuleContainer
    ) {
        super(ModMenus.CAPSULE_STORAGE.get(), containerId);

        checkContainerSize(capsuleContainer, CAPSULE_SLOT_COUNT);

        this.capsuleContainer = capsuleContainer;

        capsuleContainer.startOpen(playerInventory.player);

        // Exact same layout as vanilla dispenser.
        addCapsuleSlots(capsuleContainer);
        this.addStandardInventorySlots(playerInventory, 8, 84);
    }

    @Override
    public boolean stillValid(Player player) {
        return this.capsuleContainer.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        ItemStack originalStack = ItemStack.EMPTY;

        Slot slot = this.slots.get(slotIndex);

        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            originalStack = stack.copy();

            // Shift-clicking from capsule -> player inventory
            if (slotIndex < CAPSULE_SLOT_COUNT) {

                if (!this.moveItemStackTo(
                        stack,
                        PLAYER_INVENTORY_START,
                        HOTBAR_END,
                        true
                )) {
                    return ItemStack.EMPTY;
                }

            }

            // Shift-clicking from player inventory -> capsule
            else {

                if (!this.moveItemStackTo(
                        stack,
                        0,
                        CAPSULE_SLOT_COUNT,
                        false
                )) {
                    return ItemStack.EMPTY;
                }
            }

            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }

            if (stack.getCount() == originalStack.getCount()) {
                return ItemStack.EMPTY;
            }

            slot.onTake(player, stack);
        }

        return originalStack;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.capsuleContainer.stopOpen(player);
    }
}