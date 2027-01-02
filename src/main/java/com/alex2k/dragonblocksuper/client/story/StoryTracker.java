package com.alex2k.dragonblocksuper.client.story;

import com.alex2k.dragonblocksuper.ClientConfig;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.client.gui.PixelIcon;
import com.alex2k.dragonblocksuper.player.data.Journey;
import com.alex2k.dragonblocksuper.story.Places;
import com.alex2k.dragonblocksuper.story.Chapter;
import com.alex2k.dragonblocksuper.story.Quest;
import com.alex2k.dragonblocksuper.story.encounter.Encounters;
import com.alex2k.dragonblocksuper.story.encounter.ImageTraining;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** The current step in the top left corner, with an arrow and a distance when it leads somewhere. */
public final class StoryTracker {
    private static final String KEY = "hud.dragonblocksuper.story.";
    private static final int WIDTH = 132;
    /** Half a boss bar, which sits in the middle of the top edge. */
    private static final int BOSS_BAR_HALF_WIDTH = 91;
    private static final int BOSS_BAR_HEIGHT = 32;

    private StoryTracker() {
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || minecraft.options.hideGui || player.isSpectator()
                || minecraft.getDebugOverlay().showDebugScreen() || !ClientConfig.SHOW_STORY_TRACKER.get()
                || ImageTraining.isIn(player)) {
            return;
        }
        Component title = title();
        if (title == null) {
            return;
        }
        var font = minecraft.font;
        var lines = font.split(following(), WIDTH - 11);
        var destination = ClientStory.destination();
        int rows = Math.min(3, lines.size());
        int height = 15 + rows * 9 + (destination.isPresent() ? 11 : 0);
        float scale = ClientConfig.TRACKER_SIZE.get() / 100.0F;
        float top = g.guiWidth() / 2 - BOSS_BAR_HALF_WIDTH < WIDTH * scale + 8 ? BOSS_BAR_HEIGHT : 4;
        g.pose().pushMatrix();
        g.pose().translate(ClientConfig.TRACKER_SIDE.get() == ClientConfig.Side.LEFT ? 4
                : g.guiWidth() - 4 - WIDTH * scale, top);
        g.pose().scale(scale, scale);
        int x = 0;
        int y = 0;

        g.fill(x, y, x + WIDTH, y + height, 0xD0111B2E);
        g.outline(x, y, WIDTH, height, ClassicUi.FRAME);
        g.fill(x + 1, y + 1, x + 3, y + height - 1, ClassicUi.GOLD);
        ClassicUi.text(g, font, title, x + 7, y + 4, WIDTH - 11, ClassicUi.GOLD);
        for (int i = 0; i < rows; i++) {
            g.text(font, lines.get(i), x + 7, y + 14 + i * 9, ClassicUi.TEXT);
        }
        if (destination.isPresent()) {
            way(g, minecraft, destination.get(), x + 7, y + 15 + rows * 9,
                    deltaTracker.getGameTimeDeltaPartialTick(false));
        }
        g.pose().popMatrix();
    }

    private static Component title() {
        if (ClientStory.tracked() != null) {
            return Component.translatable(KEY + "tracked");
        }
        var challenge = ClientStory.challenge();
        if (challenge.isPresent()) {
            return Component.translatable(KEY + switch (challenge.get().kind()) {
                case SPAR -> "sparring";
                case CHORE -> "chore";
                case FIGHT -> "rematch";
            });
        }
        if (ClientStory.hunting()) {
            return Component.translatable("screen.dragonblocksuper.quests.dragon_balls");
        }
        var progress = ClientStory.progress();
        if (progress.quest().isPresent()) {
            return ClientStory.step().isEmpty() ? null
                    : Component.translatable(Quest.titleKey(progress.quest().get()));
        }
        return progress.completed().isEmpty() ? null : Component.translatable(Chapter.of(progress).nameKey());
    }

    /** What the arrow leads to: a place from the map or a chosen fight before the story. */
    private static Component following() {
        if (ClientStory.tracked() != null) {
            return Component.translatable(Places.nameKey(ClientStory.tracked()));
        }
        return ClientStory.challenge().<Component>map(challenge -> Component.translatable(challenge.nameKey()))
                .orElseGet(StoryTracker::objective);
    }

    private static Component hunt() {
        var journey = Journey.of(Minecraft.getInstance().player);
        long asleep = journey.ballsReturn() - Minecraft.getInstance().level.getGameTime();
        if (asleep > 0) {
            return Component.translatable(KEY + "balls_asleep", Journey.minutes(asleep));
        }
        if (journey.hasAllBalls()) {
            return Component.translatable(KEY + "all_balls");
        }
        return Component.translatable(KEY + "count", Component.translatable(KEY + "hunt"),
                Integer.bitCount(journey.balls()), Journey.BALLS);
    }

    /** The current step's text, for the tracker and the Quests page. */
    static Component objective() {
        var progress = ClientStory.progress();
        if (ClientStory.hunting()) {
            return hunt();
        }
        var step = ClientStory.step().orElse(null);
        if (step == null) {
            return Component.translatable(KEY + "more_to_come");
        }
        if (ClientStory.needsRadar()) {
            return Component.translatable(KEY + "needs_radar");
        }
        var text = Component.translatable(Quest.stepKey(progress.quest().orElseThrow(), step));
        int goal = switch (step.type()) {
            case DELIVER -> step.count();
            case TRIGGER -> step.count() == 1 ? 0 : step.count();
            case ENCOUNTER -> Encounters.goal(step.encounter().orElseThrow());
            default -> 0;
        };
        return goal == 0 ? text
                : Component.translatable(KEY + "count", text, Math.min(progress.count(), goal), goal);
    }

    private static void way(GuiGraphicsExtractor g, Minecraft minecraft, BlockPos to, int x, int y,
                            float partialTick) {
        var from = minecraft.player.getEyePosition(partialTick);
        double dx = to.getX() + 0.5 - from.x;
        double dz = to.getZ() + 0.5 - from.z;
        float turn = (float) Mth.atan2(-dx, dz) - minecraft.player.getViewYRot(partialTick) * Mth.DEG_TO_RAD;
        g.pose().pushMatrix();
        g.pose().translate(x + 3.5F, y + 3.5F);
        g.pose().rotate(turn);
        g.pose().translate(-3.5F, -3.5F);
        PixelIcon.ARROW.draw(g, 0, 0, ClassicUi.CYAN);
        g.pose().popMatrix();
        g.text(minecraft.font, Component.translatable(KEY + "distance", Math.round(Math.sqrt(dx * dx + dz * dz))),
                x + 12, y, ClassicUi.CYAN);
    }
}
