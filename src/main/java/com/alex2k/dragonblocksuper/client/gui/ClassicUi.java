package com.alex2k.dragonblocksuper.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

/** Modern Classic palette and drawing helpers. Rules are in docs/UI_STYLE.md. */
public final class ClassicUi {
    public static final int DIM = 0x90050810;
    public static final int OUTLINE = 0xFF05080F;
    public static final int FRAME = 0xFF3A5C96;
    public static final int FRAME_LIGHT = 0xFF5E86C4;
    public static final int FRAME_SHADOW = 0xFF223A66;
    public static final int NAVY = 0xFF111B2E;
    public static final int INSET = 0xFF0A1120;
    public static final int ROW = 0xFF192842;
    public static final int ROW_HOVER = 0xFF223556;
    public static final int CYAN = 0xFF55E4FF;
    public static final int GOLD = 0xFFFFC24A;
    public static final int ORANGE = 0xFFC9691F;
    public static final int TEXT = 0xFFF4F6FA;
    public static final int MUTED = 0xFFA9BBD6;
    public static final int DISABLED = 0xFF6F7F99;
    public static final int WARNING = 0xFFFF8A7A;
    public static final int GAIN = 0xFF8CF08C;

    public static final int HEADER_HEIGHT = 18;

    private ClassicUi() {
    }

    /** Layered instrument frame with notched corners. Content starts 4 units in. */
    public static void panel(GuiGraphicsExtractor g, int x, int y, int width, int height) {
        int right = x + width;
        int bottom = y + height;
        g.fill(x + 1, y, right - 1, bottom, OUTLINE);
        g.fill(x, y + 1, right, bottom - 1, OUTLINE);
        g.fill(x + 1, y + 1, right - 1, bottom - 1, FRAME);
        g.fill(x + 2, y + 2, right - 2, y + 3, CYAN);
        g.fill(x + 2, y + 3, x + 3, bottom - 2, CYAN);
        g.fill(x + 3, bottom - 3, right - 2, bottom - 2, FRAME_SHADOW);
        g.fill(right - 3, y + 3, right - 2, bottom - 3, FRAME_SHADOW);
        g.fill(x + 3, y + 3, right - 3, bottom - 3, NAVY);
    }

    public static void header(GuiGraphicsExtractor g, int x, int y, int width) {
        g.fill(x + 3, y + 3, x + width - 3, y + HEADER_HEIGHT, FRAME_SHADOW);
        g.fill(x + 3, y + HEADER_HEIGHT, x + width - 3, y + HEADER_HEIGHT + 1, GOLD);
    }

    public static void inset(GuiGraphicsExtractor g, int x, int y, int width, int height) {
        g.fill(x, y, x + width, y + height, FRAME_SHADOW);
        g.fill(x + 1, y + 1, x + width - 1, y + height - 1, INSET);
    }

    public static void bar(GuiGraphicsExtractor g, int x, int y, int width, int height, float fraction, int color) {
        inset(g, x, y, width, height);
        int fill = Math.round((width - 2) * Math.clamp(fraction, 0.0F, 1.0F));
        if (fill > 0) {
            g.fill(x + 1, y + 1, x + 1 + fill, y + height - 1, shade(color, fillLight(color)));
            g.fill(x + 1, y + 1, x + 1 + fill, y + 2, 0xFF000000 | color);
        }
    }

    /** Pale aura colours are darkened further so white numbers stay readable. */
    private static float fillLight(int rgb) {
        int luma = (((rgb >> 16) & 255) * 3 + ((rgb >> 8) & 255) * 6 + (rgb & 255)) / 10;
        return luma > 180 ? 0.45F : 0.62F;
    }

    /** Ten steps of power release: lit up to the current value, outlined up to the cap. */
    public static void releasePips(GuiGraphicsExtractor g, int x, int y, int width, int height, int release, int cap) {
        for (int i = 0; i < 10; i++) {
            int from = x + i * width / 10;
            int to = x + (i + 1) * width / 10 - 1;
            int percent = (i + 1) * 10;
            g.fill(from, y, to, y + height, OUTLINE);
            if (percent <= release) {
                g.fill(from, y, to, y + height, GOLD);
            } else if (percent <= cap) {
                g.fill(from, y, to, y + height, FRAME);
            }
        }
    }

    /** An 18 by 18 item well. Pass the slot position used by the menu. */
    public static void slot(GuiGraphicsExtractor g, int slotX, int slotY) {
        int x = slotX - 1;
        int y = slotY - 1;
        g.fill(x, y, x + 18, y + 18, FRAME_LIGHT);
        g.fill(x, y, x + 17, y + 17, OUTLINE);
        g.fill(x + 1, y + 1, x + 17, y + 17, ROW);
    }

    public static boolean contains(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    public static FormattedCharSequence ellipsize(Font font, Component text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text.getVisualOrderText();
        }
        FormattedText cut = font.substrByWidth(text, Math.max(0, maxWidth - font.width("…")));
        return Language.getInstance().getVisualOrder(FormattedText.composite(cut, FormattedText.of("…")));
    }

    public static void text(GuiGraphicsExtractor g, Font font, Component text, int x, int y, int maxWidth, int color) {
        g.text(font, ellipsize(font, text, maxWidth), x, y, color);
    }

    public static void centered(GuiGraphicsExtractor g, Font font, Component text, int center, int y, int maxWidth,
                                int color) {
        var line = ellipsize(font, text, maxWidth);
        g.text(font, line, center - font.width(line) / 2, y, color);
    }

    public static void right(GuiGraphicsExtractor g, Font font, Component text, int right, int y, int color) {
        g.text(font, text, right - font.width(text), y, color);
    }

    public static int shade(int rgb, float light) {
        int r = Math.min(255, (int) (((rgb >> 16) & 255) * light));
        int green = Math.min(255, (int) (((rgb >> 8) & 255) * light));
        int b = Math.min(255, (int) ((rgb & 255) * light));
        return 0xFF000000 | (r << 16) | (green << 8) | b;
    }
}
