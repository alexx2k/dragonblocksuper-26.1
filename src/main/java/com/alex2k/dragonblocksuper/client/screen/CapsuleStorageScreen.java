package com.alex2k.dragonblocksuper.client.screen;

import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.client.gui.PixelIcon;
import com.alex2k.dragonblocksuper.menu.CapsuleStorageMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class CapsuleStorageScreen
        extends AbstractContainerScreen<CapsuleStorageMenu> {

    public CapsuleStorageScreen(
            CapsuleStorageMenu menu,
            Inventory inventory,
            Component title
    ) {
        super(menu, inventory, title);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        ClassicUi.panel(g, leftPos, topPos, imageWidth, imageHeight);
        g.fill(leftPos + 3, topPos + 3, leftPos + imageWidth - 3, topPos + 13, ClassicUi.FRAME_SHADOW);
        g.fill(leftPos + 3, topPos + 13, leftPos + imageWidth - 3, topPos + 14, ClassicUi.GOLD);
        var size = menu.size();
        var first = menu.slots.getFirst();
        g.outline(leftPos + first.x - 3, topPos + first.y - 2,
                size.columns() * 18 + 4, size.rows() * 18 + 4, ClassicUi.GOLD);
        if (size.columns() == 3) {
            // Capsule emblem, where the small grid leaves room for it.
            ClassicUi.inset(g, leftPos + 18, topPos + 28, 30, 30);
            g.pose().pushMatrix();
            g.pose().translate(leftPos + 22, topPos + 32);
            g.pose().scale(3.0F, 3.0F);
            PixelIcon.CAPSULE.draw(g, 0, 0, ClassicUi.CYAN);
            g.pose().popMatrix();
        }
        // Wells come from the menu's own slot positions, so art and hit areas cannot drift apart.
        for (var slot : menu.slots) {
            ClassicUi.slot(g, leftPos + slot.x, topPos + slot.y);
            if (menu.isLocked(slot)) {
                g.outline(leftPos + slot.x - 1, topPos + slot.y - 1, 18, 18, ClassicUi.CYAN);
            }
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        ClassicUi.centered(g, font, title, imageWidth / 2, 5, imageWidth - 12, ClassicUi.TEXT);
        ClassicUi.text(g, font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, imageWidth - 16,
                ClassicUi.MUTED);
    }
}
