package com.alex2k.dragonblocksuper.client.story;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.client.gui.PixelIcon;
import com.alex2k.dragonblocksuper.story.Chapter;
import com.alex2k.dragonblocksuper.story.Quest;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** The Quests tab of the profile: story balls, the current quest up to where the player is, and finished quests. */
public final class QuestsPage {
    private static final String KEY = "screen.dragonblocksuper.quests.";
    private static final int BALLS = 7;
    private static final int MOST_STEPS = 6;

    private QuestsPage() {
    }

    /** Draws from {@code top} and stops before {@code bottom}. */
    public static void draw(GuiGraphicsExtractor g, Font font, int x, int top, int width, int bottom) {
        int y = drawBalls(g, font, x, top, width) + 4;
        y = drawCurrent(g, font, x, y, width) + 4;
        drawCompleted(g, font, x, y, width, bottom);
    }

    private static int drawBalls(GuiGraphicsExtractor g, Font font, int x, int y, int width) {
        ClassicUi.inset(g, x, y, width, 22);
        ClassicUi.text(g, font, Component.translatable(KEY + "dragon_balls"), x + 5, y + 7, width - BALLS * 17 - 10,
                ClassicUi.MUTED);
        var lit = ClientStory.dragonBalls();
        for (int stars = 1; stars <= BALLS; stars++) {
            boolean found = lit.contains(stars);
            int ballX = x + width - 3 - (BALLS - stars + 1) * 17;
            g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID,
                    "dragon_ball/" + (found ? Integer.toString(stars) : "missing")), ballX + 1, y + 4, 14, 14);
        }
        return y + 22;
    }

    private static int drawCurrent(GuiGraphicsExtractor g, Font font, int x, int y, int width) {
        var progress = ClientStory.progress();
        var id = progress.quest().filter(quest -> ClientStory.step().isPresent()).orElse(null);
        if (id == null) {
            // Nothing under way: either all done for now, or no character yet.
            var text = font.split(StoryTracker.objective(), width - 10);
            int rows = Math.min(4, text.size());
            int height = 17 + rows * 9;
            g.fill(x, y, x + width, y + height, ClassicUi.ROW);
            g.fill(x, y, x + 2, y + height, ClassicUi.GOLD);
            ClassicUi.text(g, font, Component.translatable(Chapter.of(progress).nameKey()), x + 6, y + 4,
                    width - 10, ClassicUi.GOLD);
            for (int i = 0; i < rows; i++) {
                g.text(font, text.get(i), x + 6, y + 15 + i * 9, ClassicUi.TEXT);
            }
            return y + height;
        }
        var now = font.split(StoryTracker.objective(), width - 22);
        int rows = Math.min(3, now.size());
        // A long quest from an addon shows the last few.
        var steps = ClientStory.quest(id).orElseThrow().steps();
        int first = Math.max(0, progress.step() - MOST_STEPS);
        int height = 18 + (progress.step() - first) * 11 + rows * 9 + 3;
        g.fill(x, y, x + width, y + height, ClassicUi.ROW);
        g.fill(x, y, x + 2, y + height, ClassicUi.GOLD);
        ClassicUi.text(g, font, Component.translatable(Quest.titleKey(id)), x + 6, y + 4, width - 10, ClassicUi.GOLD);
        int line = y + 17;
        for (int i = first; i < progress.step(); i++, line += 11) {
            PixelIcon.CHECK.draw(g, x + 7, line, ClassicUi.GAIN);
            ClassicUi.text(g, font, Component.translatable(Quest.stepKey(id, steps.get(i))), x + 18, line, width - 22,
                    ClassicUi.MUTED);
        }
        PixelIcon.ARROW.draw(g, x + 7, line, ClassicUi.CYAN);
        for (int i = 0; i < rows; i++) {
            g.text(font, now.get(i), x + 18, line + i * 9, ClassicUi.TEXT);
        }
        return y + height;
    }

    /** Newest first, as many as fit. */
    private static void drawCompleted(GuiGraphicsExtractor g, Font font, int x, int y, int width, int bottom) {
        for (var id : ClientStory.progress().completed().reversed()) {
            if (y + 15 > bottom) {
                return;
            }
            if (ClientStory.quest(id).isPresent()) {
                g.fill(x, y, x + width, y + 15, ClassicUi.ROW);
                g.fill(x, y, x + 2, y + 15, ClassicUi.GAIN);
                PixelIcon.CHECK.draw(g, x + 7, y + 4, ClassicUi.GAIN);
                ClassicUi.text(g, font, Component.translatable(Quest.titleKey(id)), x + 18, y + 4, width - 22,
                        ClassicUi.MUTED);
                y += 17;
            }
        }
    }
}
