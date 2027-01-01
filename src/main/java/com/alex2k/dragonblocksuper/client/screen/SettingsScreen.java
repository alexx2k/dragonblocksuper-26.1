package com.alex2k.dragonblocksuper.client.screen;

import com.alex2k.dragonblocksuper.ClientConfig;
import com.alex2k.dragonblocksuper.client.ScreenEffects;
import com.alex2k.dragonblocksuper.client.gui.ClassicButton;
import com.alex2k.dragonblocksuper.client.gui.ClassicSlider;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.client.hud.Hints;
import java.util.function.DoubleConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.jspecify.annotations.Nullable;

/** This player's own display choices. Everything takes effect and is saved at once. */
public final class SettingsScreen extends Screen {
    private static final String KEY = "screen.dragonblocksuper.settings.";
    private static final int PANEL_WIDTH = 288;
    private static final int PANEL_HEIGHT = 225;
    private static final int ROW = 19;
    private static final int ROWS_Y = 25;
    private static final int CONTROL_X = 160;
    private static final int CONTROL_WIDTH = 120;
    private static final String[] LABELS = {"screen_shake", "flash", "ki_side", "tracker", "tracker_side", "tracker_size",
            "hints", "skip_seen", "face_speaker"};

    private final @Nullable Screen parent;
    private int left;
    private int top;

    public SettingsScreen(@Nullable Screen parent) {
        super(Component.translatable(KEY + "title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        left = (width - PANEL_WIDTH) / 2;
        top = (height - PANEL_HEIGHT) / 2;
        addPercent(0, ClientConfig.SCREEN_SHAKE, 0, 100, () -> ScreenEffects.shake(1));
        addPercent(1, ClientConfig.FLASH_STRENGTH, 0, 100, () -> { });
        addSide(2, ClientConfig.KI_SIDE);
        addSwitch(3, ClientConfig.SHOW_STORY_TRACKER);
        addSide(4, ClientConfig.TRACKER_SIDE);
        addPercent(5, ClientConfig.TRACKER_SIZE, 50, 150, () -> { });
        addSwitch(6, ClientConfig.SHOW_HINTS);
        addSwitch(7, ClientConfig.SKIP_SEEN);
        addSwitch(8, ClientConfig.FACE_SPEAKER);
        int y = top + PANEL_HEIGHT - 24;
        var again = new ClassicButton(left + 8, y, 132, 18, Component.translatable(KEY + "hints_again"),
                ClassicButton.Style.NORMAL, pressed -> {
                    Hints.startOver();
                    rebuildWidgets();
                });
        again.setLocked(ClientConfig.SEEN_HINTS.get().isEmpty());
        addRenderableWidget(again);
        addRenderableWidget(new ClassicButton(left + CONTROL_X, y, CONTROL_WIDTH, 18, Component.translatable("gui.done"),
                ClassicButton.Style.PRIMARY, pressed -> onClose()));
    }

    private int rowY(int row) {
        return top + ROWS_Y + row * ROW;
    }

    private static Component label(int row) {
        return Component.translatable(KEY + LABELS[row]);
    }

    private void addPercent(int row, ModConfigSpec.IntValue setting, int least, int most, Runnable changed) {
        DoubleConsumer set = value -> {
            // In steps of five, so a round number is easy to hit.
            int percent = Math.round((float) Mth.lerp(value, least, most) / 5) * 5;
            if (percent != setting.get()) {
                setting.set(percent);
                setting.save();
                changed.run();
            }
        };
        var slider = new ClassicSlider(left + CONTROL_X, rowY(row) + 4, CONTROL_WIDTH - 34, 11, label(row),
                Mth.inverseLerp(setting.get(), (float) least, (float) most), at -> 0x27406B + (int) (at * 0x30) * 0x010101, set);
        slider.setTooltip(Tooltip.create(Component.translatable(KEY + LABELS[row] + ".tooltip")));
        addRenderableWidget(slider);
    }

    private void addSide(int row, ModConfigSpec.EnumValue<ClientConfig.Side> setting) {
        for (var side : ClientConfig.Side.values()) {
            addOption(row, side.ordinal(), side == ClientConfig.Side.LEFT ? "left" : "right", setting.get() == side, () -> {
                setting.set(side);
                setting.save();
            });
        }
    }

    private void addSwitch(int row, ModConfigSpec.BooleanValue setting) {
        for (int i = 0; i < 2; i++) {
            boolean on = i == 0;
            addOption(row, i, on ? "on" : "off", setting.get() == on, () -> {
                setting.set(on);
                setting.save();
            });
        }
    }

    private void addOption(int row, int column, String text, boolean chosen, Runnable action) {
        var name = Component.translatable(KEY + text);
        var button = new ClassicButton(left + CONTROL_X + column * 61, rowY(row) + 1, 59, 17, name,
                ClassicButton.Style.CHOICE, pressed -> {
                    action.run();
                    rebuildWidgets();
                }, ignored -> label(row).copy().append(": ").append(name));
        button.setSelected(chosen);
        button.setTooltip(Tooltip.create(Component.translatable(KEY + LABELS[row] + ".tooltip")));
        addRenderableWidget(button);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        ClassicUi.panel(g, left, top, PANEL_WIDTH, PANEL_HEIGHT);
        ClassicUi.header(g, left, top, PANEL_WIDTH);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        ClassicUi.text(g, font, title, left + 8, top + 7, PANEL_WIDTH - 16, ClassicUi.TEXT);
        for (int row = 0; row < LABELS.length; row++) {
            g.fill(left + 6, rowY(row), left + PANEL_WIDTH - 6, rowY(row) + ROW - 2, ClassicUi.ROW);
            ClassicUi.text(g, font, label(row), left + 11, rowY(row) + 6, CONTROL_X - 16, ClassicUi.TEXT);
        }
        percent(g, 0, ClientConfig.SCREEN_SHAKE.get());
        percent(g, 1, ClientConfig.FLASH_STRENGTH.get());
        percent(g, 5, ClientConfig.TRACKER_SIZE.get());
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    private void percent(GuiGraphicsExtractor g, int row, int value) {
        var text = value == 0 ? Component.translatable(KEY + "off") : Component.literal(value + "%");
        ClassicUi.right(g, font, text, left + CONTROL_X + CONTROL_WIDTH, rowY(row) + 6, ClassicUi.GOLD);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
