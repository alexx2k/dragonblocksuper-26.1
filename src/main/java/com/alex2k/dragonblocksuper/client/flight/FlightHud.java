package com.alex2k.dragonblocksuper.client.flight;

import com.alex2k.dragonblocksuper.client.data.ClientPlayerData;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.client.hud.SkillHud;
import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.flight.FlightMode;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** A small fighter beside the hotbar, shown while flying: upright to hover, head first with wind for sprint flight. */
public final class FlightHud {
    private static final int BOX = 22;

    // h hair, s skin, g gi, b belt and boots, w wind.
    private static final String[] HOVER = {
            "......h.h.......",
            ".....hhhhh......",
            ".....hsssh......",
            "......sss.......",
            "....ggggggg.....",
            "...sgggggggs....",
            "...s.ggggg.s....",
            "...s.bbbbb.s....",
            ".....ggggg......",
            ".....gg.gg......",
            ".....gg.gg......",
            ".....bb.bb......",
            "................",
            "....w..w..w.....",
            "................"};
    private static final String[] SPRINT = {
            "................",
            "................",
            "...wwww.........",
            "................",
            ".........h..h...",
            "wwww......hhhhh.",
            ".....gggg.hhhss.",
            "..bbggggbgghsss.",
            "..bbggggbggssss.",
            "......sssss.ss..",
            "................",
            "wwww............",
            "................",
            "...wwww.........",
            "................"};

    private FlightHud() {
    }

    private static boolean isBody(char pixel) {
        return pixel != '.' && pixel != 'w';
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || minecraft.options.hideGui) {
            return;
        }
        FlightMode mode = FlightClientEvents.mode(player);
        if (mode == FlightMode.NONE) {
            return;
        }
        // It comes and goes, so it sits outside the icons that stay.
        int slot = SkillHud.temporarySlot(player);
        int x = SkillHud.slotX(g, player, slot);
        int y = SkillHud.slotY(g, player, slot);
        var form = PlayerForms.active(player).orElse(null);
        int hair = form != null ? form.hairColor() : player.getExistingData(ModAttachments.CHARACTER_APPEARANCE)
                .orElse(CharacterAppearance.DEFAULT).hairColor();

        g.fill(x, y, x + BOX, y + BOX, 0xD0111B2E);
        g.outline(x, y, BOX, BOX, mode == FlightMode.SPRINT ? ClassicUi.CYAN : ClassicUi.FRAME);
        String[] rows = mode == FlightMode.SPRINT ? SPRINT : HOVER;
        // A rim behind the fighter, so dark hair still reads against the navy box.
        for (int row = 0; row < rows.length; row++) {
            for (int column = 0; column < rows[row].length(); column++) {
                if (isBody(rows[row].charAt(column))) {
                    g.fill(x + 2 + column, y + 4 + row, x + 5 + column, y + 5 + row, ClassicUi.FRAME_LIGHT);
                    g.fill(x + 3 + column, y + 3 + row, x + 4 + column, y + 6 + row, ClassicUi.FRAME_LIGHT);
                }
            }
        }
        for (int row = 0; row < rows.length; row++) {
            for (int column = 0; column < rows[row].length(); column++) {
                int color = switch (rows[row].charAt(column)) {
                    case 'h' -> 0xFF000000 | hair;
                    case 's' -> 0xFFF2C29B;
                    case 'g' -> 0xFFE8761E;
                    case 'b' -> 0xFF3A5FC4;
                    case 'w' -> ClassicUi.CYAN;
                    default -> 0;
                };
                if (color != 0) {
                    g.fill(x + 3 + column, y + 4 + row, x + 4 + column, y + 5 + row, color);
                }
            }
        }

        // What it costs. Creative flies for free.
        if (!player.hasInfiniteMaterials() && ClientPlayerData.getMaxKi() > 0) {
            float drain = PlayerStatCalculator.getFlightDrain(ClientPlayerData.getMaxKi(), mode == FlightMode.SPRINT,
                    ClientPlayerData.getKiEffort());
            g.centeredText(minecraft.font, Component.translatable("hud.dragonblocksuper.flight_drain",
                            String.format(Locale.ROOT, "%.1f", drain)),
                    x + BOX / 2, y - 10, ClassicUi.MUTED);
        }
    }
}
