package com.alex2k.dragonblocksuper.client.story;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.gui.ClassicButton;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.client.gui.PixelIcon;
import com.alex2k.dragonblocksuper.network.ChapterResultsPayload;
import com.alex2k.dragonblocksuper.story.Chapter;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** The end of a chapter: how it went and what is open now, then a look at what comes next. */
public final class ResultsScreen extends Screen {
    private static final String KEY = "screen.dragonblocksuper.results.";
    private static final int PICTURE_WIDTH = 256;
    private static final int PICTURE_HEIGHT = 112;
    private static final int WIDTH = 288;
    private static final int HEIGHT = 208;
    private static final PixelIcon[] ICONS = {PixelIcon.FIGHTER, PixelIcon.TURN, PixelIcon.CONTROL};

    private final ChapterResultsPayload results;
    private final Chapter chapter;
    private final String key;
    private final Identifier picture;
    private boolean next;
    private int left;
    private int top;

    public ResultsScreen(ChapterResultsPayload results) {
        super(Component.translatable(KEY + "ch" + results.chapter() + ".title"));
        this.results = results;
        chapter = Chapter.of(results.chapter());
        key = KEY + "ch" + chapter.number() + ".";
        picture = Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "textures/gui/after_chapter_" + chapter.number() + ".png");
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        addRenderableWidget(new ClassicButton(left + WIDTH - 108, top + HEIGHT - 25, 100, 19,
                Component.translatable(next ? "gui.done" : KEY + "next"), ClassicButton.Style.PRIMARY, pressed -> {
                    if (next) {
                        onClose();
                    } else {
                        next = true;
                        rebuildWidgets();
                    }
                }));
        if (next) {
            addRenderableWidget(new ClassicButton(left + 8, top + HEIGHT - 25, 100, 19, Component.translatable("gui.back"),
                    ClassicButton.Style.NORMAL, pressed -> {
                        next = false;
                        rebuildWidgets();
                    }));
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        ClassicUi.panel(g, left, top, WIDTH, HEIGHT);
        ClassicUi.header(g, left, top, WIDTH);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        ClassicUi.centered(g, font, Component.translatable(key + (next ? "next_title" : "title")), left + WIDTH / 2,
                top + 7, WIDTH - 16, ClassicUi.GOLD);
        if (next) {
            int x = left + (WIDTH - PICTURE_WIDTH) / 2;
            g.fill(x - 1, top + 25, x + PICTURE_WIDTH + 1, top + 27 + PICTURE_HEIGHT, ClassicUi.FRAME_LIGHT);
            g.blit(RenderPipelines.GUI_TEXTURED, picture, x, top + 26, 0, 0, PICTURE_WIDTH, PICTURE_HEIGHT,
                    PICTURE_WIDTH, PICTURE_HEIGHT);
            var lines = font.split(Component.translatable(key + "next_text"), WIDTH - 32);
            for (int i = 0; i < Math.min(4, lines.size()); i++) {
                g.text(font, lines.get(i), left + 16, top + 144 + i * 9, ClassicUi.TEXT);
            }
            return;
        }
        int minutes = results.playTicks() / 1200;
        Component[] values = {Component.translatable(KEY + "time_value", minutes / 60, minutes % 60),
                number(results.level()), number(results.fights()), number(results.defeated()), number(results.moves()),
                number(results.perfectBlocks())};
        String[] names = {"time", "level", "fights", "defeated", "moves", "perfect_blocks"};
        for (int i = 0; i < names.length; i++) {
            int x = left + 8 + i % 2 * 138;
            int y = top + 25 + i / 2 * 18;
            g.fill(x, y, x + 134, y + 16, ClassicUi.ROW);
            ClassicUi.right(g, font, values[i], x + 129, y + 4, ClassicUi.GOLD);
            ClassicUi.text(g, font, Component.translatable(KEY + names[i]), x + 5, y + 4,
                    118 - font.width(values[i]), ClassicUi.TEXT);
        }
        ClassicUi.text(g, font, Component.translatable(KEY + "open"), left + 8, top + 84, WIDTH - 16, ClassicUi.CYAN);
        for (int i = 0; i < chapter.opens().size(); i++) {
            int y = top + 95 + i * 28;
            g.fill(left + 8, y, left + WIDTH - 8, y + 26, ClassicUi.ROW);
            g.fill(left + 8, y, left + 10, y + 26, ClassicUi.GAIN);
            ICONS[i].draw(g, left + 15, y + 9, ClassicUi.GAIN);
            var lines = font.split(Component.translatable(key + "open." + chapter.opens().get(i)), WIDTH - 46);
            for (int line = 0; line < Math.min(2, lines.size()); line++) {
                g.text(font, lines.get(line), left + 28, y + (lines.size() == 1 ? 9 : 4) + line * 9, ClassicUi.TEXT);
            }
        }
    }

    private static Component number(int value) {
        return Component.literal(String.format(java.util.Locale.ROOT, "%,d", value));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
