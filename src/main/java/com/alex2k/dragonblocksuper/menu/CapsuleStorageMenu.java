package com.alex2k.dragonblocksuper.menu;

import com.alex2k.dragonblocksuper.item.storage.CapsuleSize;
import com.alex2k.dragonblocksuper.item.storage.CapsuleStorageContainer;
import com.alex2k.dragonblocksuper.menu.slot.CapsuleStorageSlot;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class CapsuleStorageMenu extends AbstractContainerMenu {

    private final CapsuleStorageContainer capsuleContainer;
    private final CapsuleSize size;
    /** Inventory index of the open capsule. It stays put while its contents are on screen. */
    private final int lockedSlot;

    /** Client side, built from the data sent with the open packet. */
    public CapsuleStorageMenu(
            int containerId,
            Inventory playerInventory,
            RegistryFriendlyByteBuf data
    ) {
        this(containerId, playerInventory, data.readEnum(CapsuleSize.class), data.readVarInt());
    }

    private CapsuleStorageMenu(
            int containerId,
            Inventory playerInventory,
            CapsuleSize size,
            int lockedSlot
    ) {
        this(
                containerId,
                playerInventory,
                new CapsuleStorageContainer(ItemStack.EMPTY, size),
                size,
                lockedSlot
        );
    }

    public CapsuleStorageMenu(
            int containerId,
            Inventory playerInventory,
            CapsuleStorageContainer capsuleContainer,
            CapsuleSize size,
            int lockedSlot
    ) {
        super(ModMenus.CAPSULE_STORAGE.get(), containerId);

        checkContainerSize(capsuleContainer, size.slots());

        this.capsuleContainer = capsuleContainer;
        this.size = size;
        this.lockedSlot = lockedSlot;

        capsuleContainer.startOpen(playerInventory.player);

        addCapsuleSlots(capsuleContainer);
        this.addStandardInventorySlots(playerInventory, 8, 84);
    }

    private void addCapsuleSlots(CapsuleStorageContainer container) {
        // The small grid sits like a dispenser's; wider ones line up with the inventory.
        int left = size.columns() == 3 ? 62 : 8;
        int top = 17 + (3 - size.rows()) * 9;

        for (int y = 0; y < size.rows(); y++) {
            for (int x = 0; x < size.columns(); x++) {
                this.addSlot(
                        new CapsuleStorageSlot(
                                container,
                                x + y * size.columns(),
                                left + x * 18,
                                top + y * 18
                        )
                );
            }
        }
    }

    public CapsuleSize size() {
        return size;
    }

    public boolean isLocked(Slot slot) {
        return slot.container instanceof Inventory && slot.getContainerSlot() == lockedSlot;
    }

    @Override
    public boolean stillValid(Player player) {
        // The server decides. It requires the very same stack to still be where it was opened.
        // Dropping it leaves that same object in the slot with nothing in it, hence the empty check.
        ItemStack capsule = capsuleContainer.stack();
        return player.level().isClientSide()
                || !capsule.isEmpty() && player.getInventory().getItem(lockedSlot) == capsule;
    }

    @Override
    public void clicked(int slotIndex, int button, ContainerInput input, Player player) {
        // Checked here too: the capsule can leave its slot between two ticks.
        if (!stillValid(player)) {
            return;
        }

        if (slotIndex >= 0 && slotIndex < this.slots.size() && isLocked(this.slots.get(slotIndex))) {
            return;
        }

        // Number keys and the off-hand key can move the capsule from under another slot.
        if (input == ContainerInput.SWAP && button == lockedSlot) {
            return;
        }

        super.clicked(slotIndex, button, input, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        ItemStack originalStack = ItemStack.EMPTY;

        Slot slot = this.slots.get(slotIndex);

        if (slot != null && slot.hasItem() && !isLocked(slot)) {
            ItemStack stack = slot.getItem();
            originalStack = stack.copy();

            // Shift-clicking from capsule -> player inventory
            if (slotIndex < size.slots()) {

                if (!this.moveItemStackTo(
                        stack,
                        size.slots(),
                        this.slots.size(),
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
                        size.slots(),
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