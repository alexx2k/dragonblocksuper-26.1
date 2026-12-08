package com.alex2k.dragonblocksuper.client;

import com.alex2k.dragonblocksuper.client.input.ModKeyMappings;
import com.alex2k.dragonblocksuper.network.FormSelectionPayload;
import com.alex2k.dragonblocksuper.player.form.PlayerForm;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public final class FormRadialScreen extends Screen {
    private static final String KEY = "screen.dragonblocksuper.forms.";
    private static final int PANEL = -1;
    private static final int HUB = -2;
    private static final int RIM = -3;
    private static final int OUTSIDE = -4;
    private static final double TURN = Math.PI * 2;

    private List<PlayerForm> forms = List.of();
    private List<Span> spans = List.of();
    private int radius;
    private int hubRadius;

    public FormRadialScreen() {
        super(Component.translatable(KEY + "title"));
    }

    @Override
    protected void init() {
        forms = minecraft.player == null ? List.of() : PlayerForms.unlocked(minecraft.player);
        radius = Math.max(24, Math.min(112, Math.min((width - 16) / 2, (height - 70) / 2)));
        hubRadius = radius * 43 / 100;
        var rows = new ArrayList<Span>();
        for (int y = -radius; y <= radius; y++) {
            int start = -radius;
            int previous = OUTSIDE;
            for (int x = -radius; x <= radius + 1; x++) {
                int next = regionAt(x, y);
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
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int cx = width / 2;
        int cy = height / 2;
        int hovered = regionAt(mouseX - cx, mouseY - cy);
        var selected = minecraft.player == null ? null : PlayerForms.selected(minecraft.player).orElse(null);
        var focus = hovered >= 0 ? forms.get(hovered) : selected;

        graphics.fill(0, 0, width, height, 0xB90A0D15);
        if (forms.isEmpty()) {
            graphics.centeredText(font, title, cx, cy - 22, 0xFFF4E9D4);
            graphics.centeredText(font, Component.translatable(KEY + "empty"), cx, cy + 4, 0xFFB9C3D6);
            return;
        }
        int rimColor = focus == null ? 0xFF71809A : shade(focus.auraColor(), 0.65F);
        int[] sectorColors = new int[forms.size()];
        for (int i = 0; i < forms.size(); i++) {
            var form = forms.get(i);
            float light = i == hovered ? 0.52F : form.equals(selected) ? 0.34F : 0.19F;
            sectorColors[i] = shade(form.auraColor(), light);
        }
        for (Span span : spans) {
            int color = switch (span.region()) {
                case HUB -> 0xFF131C2D;
                case PANEL -> 0xFF0B101A;
                case RIM -> rimColor;
                default -> sectorColors[span.region()];
            };
            graphics.fill(cx + span.start(), cy + span.y(), cx + span.end(), cy + span.y() + 1, color);
        }

        graphics.centeredText(font, title, cx, cy - radius - 24, 0xFFF4E9D4);
        if (focus != null) {
            var label = Component.translatable(focus.translationKey());
            graphics.centeredText(font, label, cx, cy - 10, 0xFFF5F7FE);
            String status = focus.equals(selected) ? "selected" : "choose";
            graphics.centeredText(font, Component.translatable(KEY + status), cx, cy + 5,
                    0xFF000000 | focus.auraColor());
        }

        double sectorSize = TURN / forms.size();
        for (int i = 0; i < forms.size(); i++) {
            double angle = -Math.PI / 2 + (i + 0.5) * sectorSize;
            int x = cx + (int) Math.round(Math.cos(angle) * radius * 0.73);
            int y = cy + (int) Math.round(Math.sin(angle) * radius * 0.73);
            var form = forms.get(i);
            int accent = 0xFF000000 | form.auraColor();
            boolean showNames = forms.size() <= 4 && radius >= 86 && font.width(Component.translatable(form.translationKey())) <= 80;
            if (showNames) {
                graphics.centeredText(font, Component.translatable(form.translationKey()), x, y - 7, 0xFFF5F7FE);
                graphics.fill(x - 5, y + 6, x + 6, y + (form.equals(selected) ? 9 : 8), accent);
            } else {
                int size = form.equals(selected) ? 5 : 3;
                for (int row = -size; row <= size; row++) {
                    int half = size - Math.abs(row);
                    graphics.fill(x - half, y + row, x + half + 1, y + row + 1, accent);
                }
            }
        }

        boolean selectedIsActive = selected != null && PlayerForms.active(minecraft.player)
                .filter(selected::equals).isPresent();
        var shortcut = selectedIsActive ? ModKeyMappings.DESCEND : ModKeyMappings.SUPER_SAIYAN;
        graphics.centeredText(font, Component.translatable(KEY + (selectedIsActive ? "revert" : "hint"),
                shortcut.getTranslatedKeyMessage()), cx, cy + radius + 13, 0xFFB9C3D6);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) {
            return super.mouseClicked(event, doubleClick);
        }
        int index = regionAt((int) event.x() - width / 2, (int) event.y() - height / 2);
        if (index >= 0 && minecraft.player != null) {
            ClientPacketDistributor.sendToServer(new FormSelectionPayload(forms.get(index).id()));
            onClose();
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int regionAt(int x, int y) {
        int distanceSquared = x * x + y * y;
        if (distanceSquared > radius * radius) {
            return OUTSIDE;
        }
        if (distanceSquared >= (radius - 2) * (radius - 2)
                || (distanceSquared >= hubRadius * hubRadius && distanceSquared < (hubRadius + 1) * (hubRadius + 1))) {
            return RIM;
        }
        if (distanceSquared < hubRadius * hubRadius) {
            return HUB;
        }
        if (forms.isEmpty()) {
            return PANEL;
        }
        if (forms.size() == 1) {
            return 0;
        }
        double angle = (Math.atan2(y, x) + Math.PI / 2 + TURN) % TURN;
        double sectorSize = TURN / forms.size();
        int index = Math.min(forms.size() - 1, (int) (angle / sectorSize));
        double offset = angle - index * sectorSize;
        double gap = Math.min(0.025, sectorSize * 0.1);
        return offset < gap || offset > sectorSize - gap ? PANEL : index;
    }

    private static int shade(int rgb, float light) {
        int r = 14 + (int) (((rgb >> 16) & 255) * light);
        int g = 19 + (int) (((rgb >> 8) & 255) * light);
        int b = 30 + (int) ((rgb & 255) * light);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private record Span(int start, int end, int y, int region) {}
}
