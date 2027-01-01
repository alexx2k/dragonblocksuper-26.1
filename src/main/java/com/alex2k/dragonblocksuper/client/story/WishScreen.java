package com.alex2k.dragonblocksuper.client.story;

import com.alex2k.dragonblocksuper.client.gui.ClassicButton;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.network.JournalPayload;
import com.alex2k.dragonblocksuper.story.Wish;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Shenron waits for a wish. Choosing one shows what it does, and only the last button spends the Dragon Balls. */
public final class WishScreen extends Screen {
    private static final String KEY = "screen.dragonblocksuper.wish.";
    private static final int WIDTH = 288;
    private static final int HEIGHT = 112;

    private Wish chosen;
    private boolean answered;
    private int left;
    private int top;

    public WishScreen() {
        super(Component.translatable(KEY + "title"));
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        // Low, so the dragon stays in view.
        top = height - HEIGHT - 4;
        var wishes = Wish.values();
        for (int i = 0; i < wishes.length; i++) {
            var wish = wishes[i];
            var button = new ClassicButton(left + 6 + i * 69, top + 36, 67, 18, Component.translatable(wish.key()),
                    ClassicButton.Style.CHOICE, pressed -> {
                        chosen = wish;
                        rebuildWidgets();
                    });
            button.setSelected(chosen == wish);
            addRenderableWidget(button);
        }
        addRenderableWidget(new ClassicButton(left + 6, top + HEIGHT - 24, 100, 18, Component.translatable(KEY + "later"),
                ClassicButton.Style.NORMAL, pressed -> onClose()));
        var grant = new ClassicButton(left + WIDTH - 126, top + HEIGHT - 24, 120, 18,
                Component.translatable(KEY + "grant"), ClassicButton.Style.PRIMARY, pressed -> {
                    answered = true;
                    ClientPacketDistributor.sendToServer(JournalPayload.wish(chosen.ordinal()));
                    minecraft.setScreen(null);
                });
        grant.setLocked(chosen == null);
        addRenderableWidget(grant);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        ClassicUi.panel(g, left, top, WIDTH, HEIGHT);
        ClassicUi.header(g, left, top, WIDTH);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        ClassicUi.text(g, font, Component.translatable("npc.dragonblocksuper.shenron"), left + 8, top + 7, WIDTH - 16,
                ClassicUi.GOLD);
        ClassicUi.text(g, font, Component.translatable(KEY + "speech"), left + 8, top + 24, WIDTH - 16, ClassicUi.TEXT);
        var lines = font.split(Component.translatable(chosen == null ? KEY + "choose" : chosen.key() + ".text"), WIDTH - 16);
        for (int i = 0; i < Math.min(3, lines.size()); i++) {
            g.text(font, lines.get(i), left + 8, top + 59 + i * 9, chosen == null ? ClassicUi.MUTED : ClassicUi.TEXT);
        }
    }

    @Override
    public void removed() {
        if (!answered && minecraft.getConnection() != null) {
            answered = true;
            ClientPacketDistributor.sendToServer(JournalPayload.wish(-1));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
