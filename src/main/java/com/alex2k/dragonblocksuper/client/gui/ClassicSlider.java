package com.alex2k.dragonblocksuper.client.gui;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleToIntFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

/** A strip of colour with a marker on it. Vanilla's slider keeps the arrow keys, dragging and narration. */
public class ClassicSlider extends AbstractSliderButton {
    private final Component name;
    private final DoubleToIntFunction color;
    private final DoubleConsumer changed;

    /** @param color RGB shown at each point from 0 to 1 */
    public ClassicSlider(int x, int y, int width, int height, Component name, double value, DoubleToIntFunction color,
                         DoubleConsumer changed) {
        super(x, y, width, height, name, value);
        this.name = name;
        this.color = color;
        this.changed = changed;
        updateMessage();
    }

    /** Moves the marker without reporting a change. */
    public void show(double value) {
        this.value = Math.clamp(value, 0.0, 1.0);
        updateMessage();
    }

    @Override
    protected void updateMessage() {
        setMessage(Component.translatable("options.percent_value", name, (int) Math.round(value * 100)));
    }

    @Override
    protected void applyValue() {
        changed.accept(value);
    }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int x = getX();
        int y = getY();
        boolean keyboard = isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
        g.fill(x, y, x + width, y + height, keyboard ? ClassicUi.CYAN : ClassicUi.OUTLINE);
        int inner = width - 2;
        int steps = Math.min(48, inner);
        for (int i = 0; i < steps; i++) {
            g.fill(x + 1 + inner * i / steps, y + 1, x + 1 + inner * (i + 1) / steps, y + height - 1,
                    0xFF000000 | color.applyAsInt((i + 0.5) / steps));
        }
        int marker = x + 4 + (int) Math.round(value * (width - 8));
        g.fill(marker - 2, y - 1, marker + 2, y + height + 1, ClassicUi.OUTLINE);
        g.fill(marker - 1, y, marker + 1, y + height, isHovered() || keyboard ? ClassicUi.GOLD : ClassicUi.TEXT);
        handleCursor(g);
    }
}
