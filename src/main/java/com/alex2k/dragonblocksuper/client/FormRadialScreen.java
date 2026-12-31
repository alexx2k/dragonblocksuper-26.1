package com.alex2k.dragonblocksuper.client;

import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.client.gui.PixelIcon;
import com.alex2k.dragonblocksuper.client.input.ModKeyMappings;
import com.alex2k.dragonblocksuper.network.FormSelectionPayload;
import com.alex2k.dragonblocksuper.player.form.PlayerForm;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.lwjgl.glfw.GLFW;

public final class FormRadialScreen extends Screen {
    private static final String KEY = "screen.dragonblocksuper.forms.";
    private static final int GAP = -1;
    private static final int HUB = -2;
    private static final int RIM = -3;
    private static final int OUTSIDE = -4;
    // Paint codes for the outer rim of a sector. Only drawing uses these, clicks still treat the rim as inert.
    private static final int OUTER_RIM = 10_000;
    private static final double TURN = Math.PI * 2;

    private List<PlayerForm> forms = List.of();
    private List<Span> spans = List.of();
    private int radius;
    private int hubRadius;
    private int centerY;
    private int keyboardIndex = -1;

    public FormRadialScreen() {
        super(Component.translatable(KEY + "title"));
    }

    @Override
    protected void init() {
        forms = minecraft.player == null ? List.of() : PlayerForms.unlocked(minecraft.player);
        keyboardIndex = Math.min(keyboardIndex, forms.size() - 1);
        // Leave room for the title above and the name and two hint lines below.
        radius = Math.max(24, Math.min(112, Math.min((width - 16) / 2, (height - 76) / 2)));
        centerY = height / 2 - 6;
        hubRadius = radius * 43 / 100;
        var rows = new ArrayList<Span>();
        for (int y = -radius; y <= radius; y++) {
            int start = -radius;
            int previous = OUTSIDE;
            for (int x = -radius; x <= radius + 1; x++) {
                int next = paintAt(x, y);
                if (next != previous) {
                    if (previous != OUTSIDE) {
                        rows.add(new Span(start, x, y, previous));
                    }
                    start = x;
                    previous = next;
                }
            }
        }
        spans = List.copyOf(rows);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        g.fill(0, 0, width, height, ClassicUi.DIM);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int cx = width / 2;
        int cy = centerY;
        if (forms.isEmpty()) {
            ClassicUi.panel(g, cx - 110, cy - 30, 220, 60);
            ClassicUi.centered(g, font, title, cx, cy - 18, 208, ClassicUi.GOLD);
            ClassicUi.centered(g, font, Component.translatable(KEY + "empty"), cx, cy + 4, 208, ClassicUi.MUTED);
            super.extractRenderState(g, mouseX, mouseY, partialTick);
            return;
        }
        var selected = minecraft.player == null ? null : PlayerForms.selected(minecraft.player).orElse(null);
        var active = minecraft.player == null ? null : PlayerForms.active(minecraft.player).orElse(null);
        int hovered = regionAt(mouseX - cx, mouseY - cy);
        int pointed = hovered >= 0 ? hovered : keyboardIndex;
        int focusIndex = pointed >= 0 ? pointed : Math.max(0, forms.indexOf(selected));
        PlayerForm focus = forms.get(focusIndex);

        for (Span span : spans) {
            g.fill(cx + span.start(), cy + span.y(), cx + span.end(), cy + span.y() + 1,
                    paintColor(span.paint(), pointed, selected));
        }

        ClassicUi.centered(g, font, title, cx, Math.max(2, cy - radius - 14), width - 8, ClassicUi.GOLD);

        double sectorSize = TURN / forms.size();
        boolean showNames = forms.size() <= 4 && radius >= 82;
        for (int i = 0; i < forms.size(); i++) {
            double angle = -Math.PI / 2 + (i + 0.5) * sectorSize;
            int x = cx + (int) Math.round(Math.cos(angle) * radius * 0.72);
            int y = cy + (int) Math.round(Math.sin(angle) * radius * 0.72);
            var form = forms.get(i);
            int accent = 0xFF000000 | form.auraColor();
            var label = Component.translatable(form.translationKey());
            if (showNames) {
                // Wrap inside the ring so names never cross the rim.
                var lines = font.split(label, radius - hubRadius - 6);
                int shown = Math.min(2, lines.size());
                for (int line = 0; line < shown; line++) {
                    g.centeredText(font, lines.get(line), x, y - 4 - (shown - line) * 9, ClassicUi.TEXT);
                }
                y += 4;
            }
            int size = form.equals(selected) ? 5 : 3;
            for (int row = -size; row <= size; row++) {
                int half = size - Math.abs(row);
                g.fill(x - half - 1, y + row, x + half + 2, y + row + 1, ClassicUi.OUTLINE);
                g.fill(x - half, y + row, x + half + 1, y + row + 1, accent);
            }
            if (form.equals(selected)) {
                PixelIcon.CHECK.draw(g, x - 3, y - 3, ClassicUi.OUTLINE);
            }
            if (i < 9 && forms.size() > 1) {
                g.centeredText(font, Integer.toString(i + 1), x, y + 7, ClassicUi.MUTED);
            }
        }

        // The hub holds the status. The full name goes under the wheel so long addon names fit.
        boolean isActive = focus.equals(active);
        boolean isSelected = focus.equals(selected);
        var status = Component.translatable(KEY + (isActive ? "active" : isSelected ? "selected" : "choose"));
        var statusLines = font.split(status, Math.max(20, hubRadius * 2 - 6));
        int statusColor = isActive ? ClassicUi.CYAN : isSelected ? ClassicUi.GOLD : ClassicUi.TEXT;
        for (int i = 0; i < Math.min(3, statusLines.size()); i++) {
            g.centeredText(font, statusLines.get(i), cx, cy - statusLines.size() * 9 / 2 + i * 9, statusColor);
        }
        // Long addon names take a second line and replace the keyboard hint. Wedge numbers remain visible.
        var nameLines = font.split(Component.translatable(focus.translationKey()), width - 16);
        int nameCount = Math.min(2, nameLines.size());
        for (int i = 0; i < nameCount; i++) {
            g.centeredText(font, nameLines.get(i), cx, cy + radius + 4 + i * 9,
                    ClassicUi.shade(focus.auraColor(), 1.0F));
        }
        int hintY = cy + radius + 6 + nameCount * 9;

        boolean selectedIsActive = selected != null && selected.equals(active);
        var shortcut = selectedIsActive ? ModKeyMappings.DESCEND : ModKeyMappings.SUPER_SAIYAN;
        ClassicUi.centered(g, font, Component.translatable(KEY + (selectedIsActive ? "revert" : "hint"),
                shortcut.getTranslatedKeyMessage()), cx, hintY, width - 8, ClassicUi.TEXT);
        if (nameCount == 1) {
            ClassicUi.centered(g, font, Component.translatable(KEY + "keys"), cx, hintY + 10, width - 8,
                    ClassicUi.MUTED);
        }
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    private int paintColor(int paint, int pointed, PlayerForm selected) {
        if (paint >= OUTER_RIM) {
            int index = paint - OUTER_RIM;
            if (forms.get(index).equals(selected)) {
                return ClassicUi.GOLD;
            }
            return index == pointed ? ClassicUi.CYAN : ClassicUi.FRAME;
        }
        if (paint == HUB) {
            return ClassicUi.NAVY;
        }
        if (paint == GAP) {
            return ClassicUi.OUTLINE;
        }
        if (paint == RIM) {
            return ClassicUi.FRAME_LIGHT;
        }
        int rgb = forms.get(paint).auraColor();
        float light = paint == pointed ? 0.42F : forms.get(paint).equals(selected) ? 0.26F : 0.12F;
        // Navy base with a tint of the form colour.
        int tint = ClassicUi.shade(rgb, light);
        int r = Math.min(255, ((tint >> 16) & 255) + 16);
        int green = Math.min(255, ((tint >> 8) & 255) + 26);
        int b = Math.min(255, (tint & 255) + 46);
        return 0xFF000000 | (r << 16) | (green << 8) | b;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) {
            return super.mouseClicked(event, doubleClick);
        }
        int index = regionAt((int) event.x() - width / 2, (int) event.y() - centerY);
        if (index >= 0) {
            choose(index);
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!forms.isEmpty()) {
            int key = event.key();
            int step = key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_DOWN
                    || key == GLFW.GLFW_KEY_TAB && !event.hasShiftDown() ? 1
                    : key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_TAB ? -1 : 0;
            if (step != 0) {
                focus(keyboardIndex < 0 ? (step > 0 ? 0 : forms.size() - 1)
                        : Math.floorMod(keyboardIndex + step, forms.size()));
                return true;
            }
            int number = key - GLFW.GLFW_KEY_1;
            if (number >= 0 && number < Math.min(9, forms.size())) {
                focus(number);
                return true;
            }
            if (event.isSelection() && keyboardIndex >= 0) {
                choose(keyboardIndex);
                return true;
            }
        }
        return super.keyPressed(event);
    }

    private void focus(int index) {
        keyboardIndex = index;
        minecraft.getNarrator().saySystemNow(Component.translatable(forms.get(index).translationKey()));
    }

    private void choose(int index) {
        if (minecraft.player != null) {
            ClientPacketDistributor.sendToServer(new FormSelectionPayload(forms.get(index).id()));
            onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int paintAt(int x, int y) {
        int region = regionAt(x, y);
        if (region == RIM && !forms.isEmpty() && x * x + y * y >= (radius - 2) * (radius - 2)) {
            return OUTER_RIM + sectorAt(x, y);
        }
        return region;
    }

    private int regionAt(int x, int y) {
        int distanceSquared = x * x + y * y;
        if (forms.isEmpty() || distanceSquared > radius * radius) {
            return OUTSIDE;
        }
        if (distanceSquared >= (radius - 2) * (radius - 2)
                || (distanceSquared >= hubRadius * hubRadius && distanceSquared < (hubRadius + 1) * (hubRadius + 1))) {
            return RIM;
        }
        if (distanceSquared < hubRadius * hubRadius) {
            return HUB;
        }
        if (forms.size() == 1) {
            return 0;
        }
        double angle = (Math.atan2(y, x) + Math.PI / 2 + TURN) % TURN;
        double sectorSize = TURN / forms.size();
        int index = sectorAt(x, y);
        double offset = angle - index * sectorSize;
        double gap = Math.min(0.025, sectorSize * 0.1);
        return offset < gap || offset > sectorSize - gap ? GAP : index;
    }

    private int sectorAt(int x, int y) {
        double angle = (Math.atan2(y, x) + Math.PI / 2 + TURN) % TURN;
        return Math.min(forms.size() - 1, (int) (angle / (TURN / forms.size())));
    }

    private record Span(int start, int end, int y, int paint) {}
}
