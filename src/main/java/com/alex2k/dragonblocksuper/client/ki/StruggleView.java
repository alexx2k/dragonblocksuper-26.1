package com.alex2k.dragonblocksuper.client.ki;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.ScreenEffects;
import com.alex2k.dragonblocksuper.client.aura.AuraMesh;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.client.input.ModKeyMappings;
import com.alex2k.dragonblocksuper.entity.ki.KiWaveEntity;
import com.alex2k.dragonblocksuper.move.MoveCasting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** What the player sees of their own struggle: who is winning, what to press, and the other fighter ahead of them. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class StruggleView {
    private static final int WIDTH = 160;
    private static final int HEIGHT = 9;
    /** Degrees per tick the view is drawn back to the other fighter. */
    private static final float TURN = 9;
    private static KiWaveEntity own;

    private StruggleView() {
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        own = null;
        if (minecraft.player == null || minecraft.level == null || minecraft.isPaused()
                || !MoveCasting.isStruggling(minecraft.player)) {
            return;
        }
        for (var entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof KiWaveEntity wave && wave.isStruggling() && wave.shooter() == minecraft.player) {
                own = wave;
            }
        }
        if (own != null) {
            // The hands must stay on the wave.
            minecraft.player.setYRot(Mth.approachDegrees(minecraft.player.getYRot(), own.getYRot(), TURN));
            minecraft.player.setXRot(Mth.approachDegrees(minecraft.player.getXRot(), own.getXRot(), TURN));
            ScreenEffects.shake(0.16F);
        }
    }

    @SubscribeEvent
    public static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CROSSHAIR,
                Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "struggle"), StruggleView::render);
    }

    private static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        var minecraft = Minecraft.getInstance();
        var rival = own == null || own.isRemoved() ? null : own.met();
        if (rival == null || minecraft.options.hideGui) {
            return;
        }
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        float mine = own.getLength(partialTick);
        float share = mine / Math.max(0.1F, mine + rival.getLength(partialTick));
        int x = (g.guiWidth() - WIDTH) / 2;
        // Above the clash, clear of the boss bars and of everything at the bottom.
        int y = Math.max(44, g.guiHeight() * 3 / 10);
        int middle = x + Math.round(WIDTH * share);
        g.fill(x - 2, y - 2, x + WIDTH + 2, y + HEIGHT + 2, ClassicUi.OUTLINE);
        half(g, x, middle, y, own.getColour());
        // Two waves of one colour still have to be told apart.
        half(g, middle, x + WIDTH, y, AuraMesh.shade(rival.getColour(), 0.55F) & 0xFFFFFF);
        // Where it started, to read the bar by.
        g.fill(x + WIDTH / 2, y - 2, x + WIDTH / 2 + 1, y + HEIGHT + 2, 0x90FFFFFF);
        g.fill(middle - 1, y - 3, middle + 2, y + HEIGHT + 3, 0xFFFFFFFF);
        boolean beat = Util.getMillis() / 120 % 2 == 0;
        ClassicUi.centered(g, minecraft.font, Component.translatable("hud.dragonblocksuper.struggle",
                ModKeyMappings.USE_TECHNIQUE_1.getTranslatedKeyMessage()), g.guiWidth() / 2, y + HEIGHT + 7, 240,
                beat ? ClassicUi.GOLD : ClassicUi.TEXT);
    }

    private static void half(GuiGraphicsExtractor g, int from, int to, int y, int color) {
        g.fill(from, y, to, y + HEIGHT, 0xFF000000 | color);
        g.fill(from, y, to, y + 3, 0x60FFFFFF);
        g.fill(from, y + HEIGHT - 3, to, y + HEIGHT, 0x50000000);
    }
}
