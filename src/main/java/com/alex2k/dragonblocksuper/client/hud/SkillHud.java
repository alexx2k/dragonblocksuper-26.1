package com.alex2k.dragonblocksuper.client.hud;

import com.alex2k.dragonblocksuper.client.data.ClientPlayerData;
import com.alex2k.dragonblocksuper.client.dodge.DodgeClientEvents;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.client.gui.PixelIcon;
import com.alex2k.dragonblocksuper.client.ki.CastClientEvents;
import com.alex2k.dragonblocksuper.client.ki.KiPreview;
import com.alex2k.dragonblocksuper.move.MoveCasting;
import com.alex2k.dragonblocksuper.move.Moves;
import com.alex2k.dragonblocksuper.move.PlayerMove;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.guard.Guard;
import com.alex2k.dragonblocksuper.player.guard.GuardMode;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Icons beside the hotbar for the chosen move, the dodge and the block, once learned. Each fills as it becomes usable again and turns
 * red when it cannot be used.
 */
public final class SkillHud {
    private static final int BOX = 22;
    private static final int PITCH = 24;
    // Past the hotbar, and past the attack indicator or a left-hander's offhand slot.
    private static final int FROM_CENTRE = 122;

    private static final int COOLDOWN_FILL = 0x6048C8F0;
    private static final int GUARD_FILL = 0x70E8B030;

    private static long brokenSince = -1;

    private SkillHud() {
    }

    /** Icons that are always there sit next to the hotbar. Ones that come and go take {@link #temporarySlot} on. */
    public static int temporarySlot(Player player) {
        return (MoveCasting.book(player).current().isPresent() ? 1 : 0)
                + (Abilities.has(player, Abilities.DODGE) ? 1 : 0) + (Abilities.has(player, Abilities.BLOCK) ? 1 : 0);
    }

    /** Narrow windows have no room for a row, so the icons stack upward instead. */
    private static boolean stacked(GuiGraphicsExtractor g, Player player) {
        return g.guiWidth() / 2 < FROM_CENTRE + (temporarySlot(player) + 1) * PITCH;
    }

    public static int slotX(GuiGraphicsExtractor g, Player player, int slot) {
        return g.guiWidth() / 2 + FROM_CENTRE + (stacked(g, player) ? 0 : slot * PITCH);
    }

    public static int slotY(GuiGraphicsExtractor g, Player player, int slot) {
        return g.guiHeight() - BOX - (stacked(g, player) ? slot * PITCH : 0);
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || minecraft.options.hideGui || player.isSpectator()) {
            return;
        }
        boolean dodge = Abilities.has(player, Abilities.DODGE);
        boolean block = Abilities.has(player, Abilities.BLOCK);
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        int ki = ClientPlayerData.getCurrentKi();
        int slot = 0;
        var move = MoveCasting.book(player).current().orElse(null);
        if (move != null) {
            drawMove(g, player, slot++, move, partialTick, ki);
        }
        if (dodge) {
            float cooldown = DodgeClientEvents.cooldown(partialTick);
            boolean lowKi = ki < PlayerStatCalculator.getDodgeCost(ClientPlayerData.getMaxKi(), ClientPlayerData.getKiEffort());
            int color = lowKi ? ClassicUi.WARNING : cooldown > 0 ? ClassicUi.MUTED : ClassicUi.TEXT;
            int frame = lowKi ? ClassicUi.WARNING : cooldown > 0 ? ClassicUi.FRAME : ClassicUi.CYAN;
            draw(g, player, slot++, PixelIcon.DODGE, 1 - cooldown, COOLDOWN_FILL, color, frame);
        }
        if (block) {
            GuardMode mode = Guard.mode(player);
            long now = player.level().getGameTime();
            brokenSince = mode != GuardMode.BROKEN ? -1 : brokenSince < 0 ? now : brokenSince;
            float wait = brokenSince < 0 ? 0
                    : Math.clamp(1 - (now - brokenSince + partialTick) / Guard.BROKEN.value(), 0.0F, 1.0F);
            boolean unusable = mode == GuardMode.BROKEN || ki <= 0;
            int color = unusable ? ClassicUi.WARNING : mode == GuardMode.UP ? ClassicUi.GOLD : ClassicUi.TEXT;
            int frame = unusable ? ClassicUi.WARNING : mode == GuardMode.UP ? ClassicUi.GOLD : ClassicUi.CYAN;
            // Counts the cooldown up in blue, and what is left of a worn guard down in gold.
            boolean broken = mode == GuardMode.BROKEN;
            float strength = player.getExistingData(ModAttachments.GUARD_STRENGTH).orElse(100) / 100.0F;
            draw(g, player, slot, PixelIcon.BLOCK, broken ? 1 - wait : strength, broken ? COOLDOWN_FILL : GUARD_FILL,
                    color, frame);
        }
    }

    private static void drawMove(GuiGraphicsExtractor g, LocalPlayer player, int slot, PlayerMove own,
                                 float partialTick, int ki) {
        var move = Moves.find(own.move()).orElse(null);
        var stats = ClientPlayerData.moveStats(own);
        int x = slotX(g, player, slot);
        int y = slotY(g, player, slot);
        float charge = CastClientEvents.localCharge(player);
        var cooldown = MoveCasting.cooldowns(player).get(own.move());
        float wait = cooldown == null ? 0 : Math.clamp((cooldown.readyAt() - player.level().getGameTime() - partialTick)
                / Math.max(1, cooldown.length()), 0.0F, 1.0F);
        boolean unusable = stats == null || !Abilities.hasLearned(player, own.move()) || ki < stats.kiCost();
        g.fill(x, y, x + BOX, y + BOX, 0xD0111B2E);
        float full = charge >= 0 ? charge : 1 - wait;
        if (charge >= 0 || wait > 0) {
            int filled = Math.round((BOX - 2) * full);
            g.fill(x + 1, y + BOX - 1 - filled, x + BOX - 1, y + BOX - 1, charge >= 0 ? GUARD_FILL : COOLDOWN_FILL);
        }
        if (move != null) {
            KiPreview.icon(g, x + 1, y + 1, BOX - 2, move.style(), own.trim(), MoveCasting.color(player, own), own.core(),
                    wait > 0 ? 0.45F : 1);
        }
        g.outline(x, y, BOX, BOX, charge >= 0 ? ClassicUi.GOLD : unusable ? ClassicUi.WARNING
                : wait > 0 ? ClassicUi.FRAME : ClassicUi.CYAN);
        var number = Integer.toString(MoveCasting.book(player).selected() + 1);
        g.text(Minecraft.getInstance().font, number, x + 2, y + 2, unusable ? ClassicUi.WARNING : ClassicUi.TEXT);
        if (charge >= 0) {
            // Under the crosshair too, where the player is looking.
            int middle = g.guiWidth() / 2;
            int bar = g.guiHeight() / 2 + 12;
            g.fill(middle - 16, bar, middle + 16, bar + 4, ClassicUi.OUTLINE);
            g.fill(middle - 15, bar + 1, middle - 15 + Math.round(30 * charge), bar + 3,
                    charge >= 1 ? ClassicUi.GOLD : ClassicUi.shade(MoveCasting.color(player, own), 1));
        }
    }

    /** {@code full} runs from 0 to 1. A full box shows no fill, to stay quiet. */
    private static void draw(GuiGraphicsExtractor g, Player player, int slot, PixelIcon icon, float full, int fill,
                             int color, int frame) {
        int x = slotX(g, player, slot);
        int y = slotY(g, player, slot);
        g.fill(x, y, x + BOX, y + BOX, 0xD0111B2E);
        if (full < 1) {
            int filled = Math.round((BOX - 2) * full);
            g.fill(x + 1, y + BOX - 1 - filled, x + BOX - 1, y + BOX - 1, fill);
        }
        g.outline(x, y, BOX, BOX, frame);
        g.pose().pushMatrix();
        g.pose().translate(x + 4, y + 4);
        g.pose().scale(2, 2);
        icon.draw(g, 0, 0, color);
        g.pose().popMatrix();
    }
}
