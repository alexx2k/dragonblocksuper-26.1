package com.alex2k.dragonblocksuper.client.hud;

import com.alex2k.dragonblocksuper.client.data.ClientPlayerData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.DeltaTracker;

public final class KiHudLayer {

    private KiHudLayer() {
    }

    public static void render(
            GuiGraphicsExtractor guiGraphics,
            DeltaTracker deltaTracker
    ) {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.player == null) {
            return;
        }

        int currentKi = ClientPlayerData.getCurrentKi();
        int maxKi = ClientPlayerData.getMaxKi();

        if (maxKi <= 0) {
            return;
        }

        int barWidth = 140;
        int barHeight = 11;

        int screenWidth = guiGraphics.guiWidth();
        int screenHeight = guiGraphics.guiHeight();

        int x = 10;
        int y = screenHeight - 30;

        float percentage = Math.clamp(
                (float) currentKi / maxKi,
                0.0F,
                1.0F
        );

        int filledWidth = (int) (barWidth * percentage);

        // Background
        guiGraphics.fill(
                x,
                y,
                x + barWidth,
                y + barHeight,
                0xAA000000
        );

        // Ki fill
        guiGraphics.fill(
                x,
                y,
                x + filledWidth,
                y + barHeight,
                0xFF00AEEF
        );

        String text = currentKi + " / " + maxKi;

        int textWidth = minecraft.font.width(text);

        int textX = x + (barWidth - textWidth) / 2;
        int textY = y + 1;

        guiGraphics.text(
                minecraft.font,
                text,
                textX,
                textY,
                0xFFFFFFFF
        );
    }
}