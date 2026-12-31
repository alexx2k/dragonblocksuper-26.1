package com.alex2k.dragonblocksuper.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/**
 * Beveled button. Extending vanilla's Button keeps mouse, Enter and Space activation, narration and sounds.
 * A locked button stays focusable so keyboard users can read about it, but does nothing when pressed.
 */
public class ClassicButton extends Button {
    public enum Style { NORMAL, PRIMARY, TAB, CHOICE }

    private final Style style;
    private boolean selected;
    private boolean locked;
    private long pressedAt = -1000;

    public ClassicButton(int x, int y, int width, int height, Component label, Style style, OnPress onPress) {
        this(x, y, width, height, label, style, onPress, DEFAULT_NARRATION);
    }

    public ClassicButton(int x, int y, int width, int height, Component label, Style style, OnPress onPress,
                         CreateNarration narration) {
        super(x, y, width, height, label, onPress, narration);
        this.style = style;
        if (width > 24 && Minecraft.getInstance().font.width(label) > width - 6) {
            setTooltip(Tooltip.create(label));
        }
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    public boolean isSelected() {
        return selected;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    public boolean isLocked() {
        return locked;
    }

    @Override
    public void onPress(InputWithModifiers input) {
        if (!locked) {
            pressedAt = Util.getMillis();
            super.onPress(input);
        }
    }

    @Override
    public void playDownSound(SoundManager soundManager) {
        if (!locked) {
            super.playDownSound(soundManager);
        }
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int x = getX();
        int y = getY();
        int right = x + getWidth();
        int bottom = y + getHeight();
        boolean usable = active && !locked;
        boolean pressed = usable && Util.getMillis() - pressedAt < 120;
        boolean keyboardFocus = isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
        boolean lit = usable && (isHovered() || keyboardFocus);
        boolean primary = style == Style.PRIMARY;
        boolean tabOn = style == Style.TAB && selected;

        if (keyboardFocus) {
            g.fill(x - 1, y - 1, right + 1, bottom + 1, ClassicUi.CYAN);
        }
        g.fill(x, y, right, bottom, ClassicUi.OUTLINE);
        if (!usable) {
            g.fill(x + 1, y + 1, right - 1, bottom - 1, 0xFF1A2438);
        } else if (tabOn) {
            g.fill(x + 1, y + 1, right - 1, bottom, ClassicUi.NAVY);
            g.fill(x + 1, y + 1, right - 1, y + 3, ClassicUi.GOLD);
        } else {
            int face = primary ? (lit ? 0xFFDE7C2E : ClassicUi.ORANGE) : (lit ? 0xFF33558C : 0xFF27406B);
            int light = primary ? ClassicUi.GOLD : (lit ? ClassicUi.CYAN : ClassicUi.FRAME_LIGHT);
            int dark = primary ? 0xFF6E3608 : 0xFF152540;
            g.fill(x + 1, y + 1, right - 1, bottom - 1, face);
            g.fill(x + 1, y + 1, right - 1, y + 2, pressed ? dark : light);
            g.fill(x + 1, y + 2, x + 2, bottom - 3, pressed ? dark : light);
            g.fill(x + 1, bottom - 3, right - 1, bottom - 1, pressed ? light : dark);
        }
        if (style == Style.CHOICE && selected) {
            g.outline(x - 1, y - 1, getWidth() + 2, getHeight() + 2, ClassicUi.GOLD);
        }

        var font = Minecraft.getInstance().font;
        int color = !usable ? ClassicUi.DISABLED : tabOn ? ClassicUi.GOLD : ClassicUi.TEXT;
        ClassicUi.centered(g, font, getMessage(), x + getWidth() / 2, y + (getHeight() - 8) / 2 + (pressed ? 1 : 0),
                getWidth() - 4, color);
    }
}
