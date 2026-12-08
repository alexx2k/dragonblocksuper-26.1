package com.alex2k.dragonblocksuper.client.hud;

import com.alex2k.dragonblocksuper.client.data.ClientPlayerData;
import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public final class KiHudLayer {
    private static final int SCREEN_MARGIN = 8;
    private static final int BAR_HEIGHT = 13;
    private static final int MAX_BAR_WIDTH = 140;
    // Vanilla's hotbar is 182 pixels wide. Reserve another 33 pixels on each side for offhand and attack indicators.
    private static final int HOTBAR_HALF_WIDTH_WITH_INDICATORS = 124;

    private KiHudLayer() {
    }

    public static void render(GuiGraphicsExtractor guiGraphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) {
            return;
        }

        int currentKi = ClientPlayerData.getCurrentKi();
        int maxKi = ClientPlayerData.getMaxKi();
        if (maxKi <= 0) {
            return;
        }

        String label = currentKi + " / " + maxKi;
        Component release = Component.translatable("hud.dragonblocksuper.release",
                ClientPlayerData.getReleasePercent(), ClientPlayerData.getMaxReleasePercent());
        int screenWidth = guiGraphics.guiWidth();
        int screenHeight = guiGraphics.guiHeight();
        int centerX = screenWidth / 2;
        int minimumWidth = Math.max(64, Math.max(minecraft.font.width(label), minecraft.font.width(release)) + 8);
        int preferredWidth = Math.min(MAX_BAR_WIDTH, Math.max(minimumWidth, screenWidth / 4));
        int sideWidth = centerX - HOTBAR_HALF_WIDTH_WITH_INDICATORS - 2 * SCREEN_MARGIN;
        boolean fitsBesideHotbar = sideWidth >= Math.min(minimumWidth, MAX_BAR_WIDTH);
        int availableWidth = fitsBesideHotbar ? sideWidth : screenWidth - 2 * SCREEN_MARGIN;
        int barWidth = Math.min(preferredWidth, availableWidth);
        if (barWidth <= 2) {
            return;
        }

        int x = fitsBesideHotbar ? SCREEN_MARGIN : (screenWidth - barWidth) / 2;
        int statusHeight = Math.max(minecraft.gui.leftHeight, minecraft.gui.rightHeight);
        // On narrow screens, leave room for vanilla status rows and the action bar message.
        int bottomInset = fitsBesideHotbar ? 10 : Math.max(68, statusHeight + 9) + minecraft.font.lineHeight + 4;
        int y = Math.max(SCREEN_MARGIN + minecraft.font.lineHeight + 2, screenHeight - bottomInset - BAR_HEIGHT);

        int auraColor = minecraft.player.getExistingData(ModAttachments.CHARACTER_APPEARANCE)
                .orElse(CharacterAppearance.DEFAULT).auraColor();
        float fraction = Math.clamp((float) currentKi / maxKi, 0.0F, 1.0F);
        int fillWidth = Math.round((barWidth - 2) * fraction);

        if (minecraft.font.width(release) <= barWidth) {
            guiGraphics.centeredText(minecraft.font, release, x + barWidth / 2, y - minecraft.font.lineHeight - 2, 0xFFFFFFFF);
        }
        guiGraphics.fill(x, y, x + barWidth, y + BAR_HEIGHT, 0xC8000000);
        if (fillWidth > 0) {
            guiGraphics.fill(x + 1, y + 1, x + 1 + fillWidth, y + BAR_HEIGHT - 1, 0xFF000000 | auraColor);
        }

        if (minecraft.font.width(label) + 4 <= barWidth) {
            guiGraphics.centeredText(minecraft.font, label, x + barWidth / 2, y + 2, 0xFFFFFFFF);
        }
    }
}
