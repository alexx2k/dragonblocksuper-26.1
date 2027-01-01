package com.alex2k.dragonblocksuper.client.hud;

import com.alex2k.dragonblocksuper.ClientConfig;
import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.data.ClientPlayerData;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.client.gui.FormName;
import com.alex2k.dragonblocksuper.client.input.ClientInputHandler;
import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.form.PlayerForm;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;

/**
 * Ki, power release and form readout. Wide screens get a cluster in the bottom left corner. Narrow screens stack it
 * above the hunger bar and tell vanilla how much height it used, so air bubbles and messages stay clear.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class KiHudLayer {
    private static final int WIDE_WIDTH = 124;
    private static final int WIDE_HEIGHT = 34;
    private static final int STACKED_WIDTH = 81;
    private static final int STACKED_HEIGHT = 27;
    // Half the hotbar plus the offhand slot and attack indicator.
    private static final int HOTBAR_HALF_WIDTH = 124;
    private static final float LOW_KI = 0.2F;

    // Top of the stacked readout in the last frame. Chat draws after the status layers and reads it.
    private static int stackedTop;

    private KiHudLayer() {
    }

    private static boolean visible(Minecraft minecraft) {
        return minecraft.player != null && !minecraft.options.hideGui && !minecraft.player.isSpectator()
                && ClientPlayerData.getMaxKi() > 0;
    }

    private static boolean wide(int guiWidth) {
        return guiWidth / 2 - HOTBAR_HALF_WIDTH >= WIDE_WIDTH + 8;
    }

    /** Chat would otherwise cover the stacked readout on narrow screens. */
    @SubscribeEvent
    public static void raiseChat(CustomizeGuiOverlayEvent.Chat event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (visible(minecraft) && !wide(minecraft.getWindow().getGuiScaledWidth())) {
            // Raise chat only as far as needed. Air bubbles and extra hearts move the readout up.
            int overlap = event.getPosY() - stackedTop + 1;
            if (stackedTop > 0 && overlap > 0) {
                event.setPosY(event.getPosY() - overlap);
            }
        }
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!visible(minecraft)) {
            return;
        }
        int aura = minecraft.player.getExistingData(ModAttachments.CHARACTER_APPEARANCE)
                .orElse(CharacterAppearance.DEFAULT).auraColor();
        PlayerForm form = PlayerForms.active(minecraft.player).orElse(null);
        int maxKi = ClientPlayerData.getMaxKi();
        boolean low = ClientPlayerData.getCurrentKi() < maxKi * LOW_KI;
        // Local input only. The server regenerates Ki while charging.
        boolean charging = ClientInputHandler.isCharging() && ClientPlayerData.getCurrentKi() < maxKi;

        if (wide(g.guiWidth())) {
            boolean right = ClientConfig.KI_SIDE.get() == ClientConfig.Side.RIGHT;
            int x = right ? g.guiWidth() - WIDE_WIDTH - 10 : 4;
            // On the right it goes above the skill icons.
            int y = g.guiHeight() - WIDE_HEIGHT - (right ? 27 : 3);
            g.fill(x, y, x + WIDE_WIDTH + 6, y + WIDE_HEIGHT, 0xD0111B2E);
            int frame = low && (Util.getMillis() / 500) % 2 == 0 ? ClassicUi.WARNING
                    : charging ? ClassicUi.CYAN : ClassicUi.FRAME;
            g.outline(x, y, WIDE_WIDTH + 6, WIDE_HEIGHT, frame);
            g.fill(x + 1, y + 1, x + 3, y + WIDE_HEIGHT - 1, 0xFF000000 | (form == null ? aura : form.auraColor()));
            drawReadout(g, minecraft, x + 4, y + 3, WIDE_WIDTH - 1, 12, aura, form, low, charging);
        } else {
            var gui = minecraft.gui;
            int x = g.guiWidth() / 2 + 10;
            int y = g.guiHeight() - gui.rightHeight - STACKED_HEIGHT + 10;
            drawReadout(g, minecraft, x, y, STACKED_WIDTH, 11, aura, form, low, charging);
            gui.rightHeight += STACKED_HEIGHT;
            stackedTop = y;
        }
    }

    private static void drawReadout(GuiGraphicsExtractor g, Minecraft minecraft, int x, int y, int width,
                                    int barHeight, int aura, PlayerForm form, boolean low, boolean charging) {
        var font = minecraft.font;
        int current = ClientPlayerData.getCurrentKi();
        int max = ClientPlayerData.getMaxKi();
        int release = ClientPlayerData.getReleasePercent();

        // The narrow readout drops the "PWR" label so the state name has room.
        var power = width > STACKED_WIDTH ? Component.translatable("hud.dragonblocksuper.release_short", release)
                : Component.literal(release + "%");
        ClassicUi.right(g, font, power, x + width, y, ClassicUi.GOLD);
        int room = width - font.width(power) - 4;
        Component state = charging ? Component.translatable("hud.dragonblocksuper.charging")
                : low ? Component.translatable("hud.dragonblocksuper.low_ki")
                : form == null ? Component.translatable("hud.dragonblocksuper.ki") : FormName.fitting(font, form, room);
        int stateColor = charging ? ClassicUi.CYAN : low ? ClassicUi.WARNING
                : form == null ? ClassicUi.TEXT : ClassicUi.shade(form.auraColor(), 1.0F);
        ClassicUi.text(g, font, state, x, y, room, stateColor);

        int barY = y + 10;
        ClassicUi.bar(g, x, barY, width, barHeight, (float) current / max, aura);
        String amount = current + " / " + max;
        if (charging) {
            // Stripes stop short of the numbers.
            int clearFrom = x + (width - font.width(amount)) / 2 - 2;
            int clearTo = clearFrom + font.width(amount) + 4;
            int offset = (int) (Util.getMillis() / 80 % 8);
            for (int stripe = x + 2 + offset; stripe < x + width - 3; stripe += 8) {
                if (stripe + 2 <= clearFrom || stripe >= clearTo) {
                    g.fill(stripe, barY + 2, stripe + 2, barY + barHeight - 2, 0x60FFFFFF);
                }
            }
        }
        g.centeredText(font, amount, x + width / 2, barY + (barHeight - 7) / 2, ClassicUi.TEXT);
        ClassicUi.releasePips(g, x, barY + barHeight + 1, width, 4, release,
                ClientPlayerData.getMaxReleasePercent());
    }
}
