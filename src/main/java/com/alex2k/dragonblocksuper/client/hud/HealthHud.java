package com.alex2k.dragonblocksuper.client.hud;

import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

/**
 * Health as one bar with a percentage, in place of the hearts. It stays the same size however much health a fighter
 * has. Absorption is a gold strip along the top.
 */
public final class HealthHud {
    private static final int WIDTH = 81;
    private static final int HEIGHT = 10;
    private static final float LOW = 0.25F;
    private static final int HEALTHY = 0xE0382E;
    private static final int POISONED = 0x8F9A1E;
    private static final int WITHERED = 0x4A4048;
    private static final int FROZEN = 0x58A8D8;

    private HealthHud() {
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options.hideGui || minecraft.gameMode == null || !minecraft.gameMode.canHurtPlayer()
                || !(minecraft.getCameraEntity() instanceof Player player)) {
            return;
        }
        // Rows above, such as armor, start from this height.
        int x = g.guiWidth() / 2 - 91;
        int y = g.guiHeight() - minecraft.gui.leftHeight;
        minecraft.gui.leftHeight += HEIGHT + 1;

        float max = Math.max(1, player.getMaxHealth());
        float share = Mth.clamp(player.getHealth() / max, 0, 1);
        int color = player.hasEffect(MobEffects.WITHER) ? WITHERED : player.hasEffect(MobEffects.POISON) ? POISONED
                : player.isFullyFrozen() ? FROZEN : HEALTHY;
        ClassicUi.bar(g, x, y - 1, WIDTH, HEIGHT, share, color);
        float absorption = player.getAbsorptionAmount();
        if (absorption > 0) {
            int shield = Math.max(1, Math.round((WIDTH - 2) * Math.min(1, absorption / max)));
            g.fill(x + 1, y, x + 1 + shield, y + 2, ClassicUi.GOLD);
        }
        boolean hurt = player.hurtTime > 0;
        boolean low = share <= LOW && (Util.getMillis() / 400) % 2 == 0;
        if (hurt || low) {
            g.outline(x, y - 1, WIDTH, HEIGHT, hurt ? ClassicUi.TEXT : ClassicUi.WARNING);
        }
        g.centeredText(minecraft.font, percent(share) + "%", x + WIDTH / 2, y, ClassicUi.TEXT);
    }

    /** Never 0% while alive, and 100% only when truly full. */
    private static int percent(float share) {
        return share <= 0 ? 0 : share >= 1 ? 100 : Mth.clamp(Math.round(share * 100), 1, 99);
    }
}
