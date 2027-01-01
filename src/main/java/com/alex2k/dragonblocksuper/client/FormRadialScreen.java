package com.alex2k.dragonblocksuper.client;

import com.alex2k.dragonblocksuper.client.aura.AuraMesh;
import com.alex2k.dragonblocksuper.client.aura.AuraPainter;
import com.alex2k.dragonblocksuper.client.form.FormFigure;
import com.alex2k.dragonblocksuper.client.gui.ClassicButton;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.client.gui.PixelIcon;
import com.alex2k.dragonblocksuper.client.input.ModKeyMappings;
import com.alex2k.dragonblocksuper.client.screen.CharacterScreen;
import com.alex2k.dragonblocksuper.network.FormSelectionPayload;
import com.alex2k.dragonblocksuper.network.PowerControlPayload;
import com.alex2k.dragonblocksuper.player.form.PlayerForm;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.lwjgl.glfw.GLFW;

/** The transformation wheel: the player in each pinned form, round their base form in the middle. */
public final class FormRadialScreen extends Screen {
    private static final String KEY = "screen.dragonblocksuper.forms.";
    /** The middle of the wheel. Forms count from 0. */
    private static final int BASE = -1;
    private static final int NOTHING = -2;
    private static final float TURN = (float) Math.PI * 2;
    private static final float HUB = 0.38F;
    private static final int OPENING = 160;
    // Title above the wheel, and the name with two lines below it.
    private static final int ABOVE = 26;
    private static final int BELOW = 40;

    private final float[] lift = new float[PlayerForms.WHEEL_SIZE + 1];
    private List<PlayerForm> forms = List.of();
    private long openedAt;
    private long drawnAt;
    private int radius;
    private int centerX;
    private int centerY;
    private int pointed = NOTHING;
    private int keyboard = NOTHING;
    private double lastMouseX = Double.NaN;
    private double lastMouseY;

    public FormRadialScreen() {
        super(Component.translatable(KEY + "title"));
    }

    @Override
    protected void init() {
        forms = minecraft.player == null ? List.of() : PlayerForms.wheel(minecraft.player);
        keyboard = Math.min(keyboard, forms.size() - 1);
        if (openedAt == 0) {
            openedAt = drawnAt = Util.getMillis();
        }
        radius = Math.max(40, Math.min(116, Math.min((width - 24) / 2, (height - ABOVE - BELOW) / 2)));
        centerX = width / 2;
        centerY = (height + ABOVE - BELOW) / 2;
        boolean any = minecraft.player != null && !PlayerForms.unlocked(minecraft.player).isEmpty();
        if (any) {
            addRenderableWidget(new ClassicButton(width - 66, 4, 62, 16, Component.translatable(KEY + "edit"),
                    ClassicButton.Style.NORMAL, pressed -> minecraft.setScreen(CharacterScreen.forms())));
        }
    }

    @Override
    public void tick() {
        // A form may be unlocked while this is open.
        if (minecraft.player != null && !PlayerForms.wheel(minecraft.player).equals(forms)) {
            rebuildWidgets();
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        g.fill(0, 0, width, height, ClassicUi.DIM);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        var player = minecraft.player;
        if (player == null) {
            return;
        }
        if (forms.isEmpty()) {
            boolean any = !PlayerForms.unlocked(player).isEmpty();
            int cy = height / 2;
            ClassicUi.panel(g, centerX - 120, cy - 30, 240, 60);
            ClassicUi.centered(g, font, title, centerX, cy - 18, 228, ClassicUi.GOLD);
            ClassicUi.centered(g, font, Component.translatable(KEY + (any ? "nothing_pinned" : "empty")), centerX, cy + 4,
                    228, ClassicUi.MUTED);
            super.extractRenderState(g, mouseX, mouseY, partialTick);
            return;
        }
        // The mouse takes over from the keyboard as soon as it moves.
        if (mouseX != lastMouseX || mouseY != lastMouseY) {
            if (!Double.isNaN(lastMouseX)) {
                keyboard = NOTHING;
            }
            lastMouseX = mouseX;
            lastMouseY = mouseY;
        }
        var selected = PlayerForms.selected(player).orElse(null);
        var active = PlayerForms.active(player).orElse(null);
        pointed = keyboard != NOTHING ? keyboard : regionAt(mouseX - centerX, mouseY - centerY);
        int focus = pointed != NOTHING ? pointed : forms.indexOf(active != null ? active : selected);
        PlayerForm shown = focus >= 0 ? forms.get(focus) : pointed == BASE ? null : active != null ? active : selected;

        animate();
        drawWheel(g, active, selected, shown);
        for (int i = 0; i < forms.size(); i++) {
            drawForm(g, i, forms.get(i), active, selected);
        }
        int hub = Math.round(radius * HUB * opening());
        float scale = hub * 1.72F / FormFigure.HEIGHT;
        FormFigure.draw(g, player, null, sway(0), scale, centerX - hub + 3, centerY - hub + 2, centerX + hub - 3,
                centerY + hub - 3);

        ClassicUi.centered(g, font, title, centerX, 5, width - 140, ClassicUi.GOLD);
        drawText(g, shown, active, selected);
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    private void animate() {
        long now = Util.getMillis();
        float step = Math.min(1, (now - drawnAt) / 90.0F);
        drawnAt = now;
        for (int i = 0; i < lift.length; i++) {
            lift[i] += ((pointed == i - 1 ? 1 : 0) - lift[i]) * step;
        }
    }

    private float opening() {
        float left = 1 - Mth.clamp((Util.getMillis() - openedAt) / (float) OPENING, 0, 1);
        return 1 - 0.18F * left * left;
    }

    private static float sway(int seed) {
        return 14 * Mth.sin(AuraPainter.seconds() * 0.9F + seed * 1.7F);
    }

    private void drawWheel(GuiGraphicsExtractor g, PlayerForm active, PlayerForm selected, PlayerForm shown) {
        float size = radius * opening();
        float hub = size * HUB;
        int glow = shown == null ? 0x3A6EA8 : shown.auraColor();
        float time = AuraPainter.seconds();
        AuraPainter.paint(g, 0, 0, width, height, sink -> {
            ring(sink, 0, TURN, 0, 0, size * 1.7F, argb(glow, 0.20F), argb(glow, 0));
            // Fine marks round the edge, like an instrument.
            for (int i = 0; i < 72; i++) {
                float angle = i * TURN / 72;
                boolean major = i % 6 == 0;
                ring(sink, angle - 0.007F, angle + 0.007F, 0, size + 6, size + (major ? 10 : 8),
                        argb(ClassicUi.FRAME_LIGHT, major ? 0.8F : 0.4F), argb(ClassicUi.FRAME_LIGHT, 0));
            }
            for (int i = 0; i < forms.size(); i++) {
                var form = forms.get(i);
                float up = lift[i + 1];
                float half = TURN / forms.size() / 2;
                float from = angle(i) - half;
                float to = angle(i) + half;
                float gap = forms.size() == 1 ? 0 : 1.5F;
                float outer = size + 4 * up;
                float inner = hub + 4;
                boolean isActive = form.equals(active);
                float tint = 0.14F + 0.12F * up + (isActive ? 0.10F + 0.03F * Mth.sin(time * 4) : 0);
                int deep = mix(ClassicUi.INSET, form.auraColor(), tint * 0.3F);
                int bright = mix(ClassicUi.NAVY, form.auraColor(), tint * 1.3F);
                // Dark for most of the way, so the figure stands out and only the edge takes the colour.
                float bend = Mth.lerp(0.62F, inner, outer);
                int middle = mix(deep, bright, 0.3F);
                ring(sink, from, to, gap, inner, bend, argb(deep, 0.94F), argb(middle, 0.94F));
                ring(sink, from, to, gap, bend, outer - 2.5F, argb(middle, 0.94F), argb(bright, 0.94F));
                int edge = form.equals(selected) ? ClassicUi.GOLD : mix(ClassicUi.FRAME, form.auraColor(), 0.35F + 0.5F * up);
                smooth(sink, from, to, gap, outer - 2, outer + (form.equals(selected) ? 1 : 0), argb(edge, 1),
                        argb(edge, 1));
                smooth(sink, from, to, gap, inner, inner + 1, argb(form.auraColor(), 0.55F),
                        argb(form.auraColor(), 0.55F));
                if (isActive) {
                    float pulse = 0.35F + 0.15F * Mth.sin(time * 4);
                    ring(sink, from, to, gap, outer + 1, outer + 9, argb(form.auraColor(), pulse),
                            argb(form.auraColor(), 0));
                }
            }
            float up = lift[0];
            smooth(sink, 0, TURN, 0, 0, hub, argb(mix(ClassicUi.NAVY, 0x55E4FF, 0.10F + 0.14F * up), 0.95F),
                    argb(ClassicUi.INSET, 0.95F));
            int rim = active == null ? ClassicUi.CYAN : mix(ClassicUi.FRAME, 0x55E4FF, up);
            smooth(sink, 0, TURN, 0, hub - 1.5F, hub, argb(rim, 1), argb(rim, 1));
        });
    }

    private void drawForm(GuiGraphicsExtractor g, int index, PlayerForm form, PlayerForm active, PlayerForm selected) {
        float up = lift[index + 1];
        float size = radius * opening();
        float middle = size * (1 + HUB) / 2 + 2 + 2 * up;
        float room = size * (1 - HUB) - 9;
        if (forms.size() > 3) {
            // Side by side they get narrower than the ring is deep.
            room = Math.min(room, (float) (2 * middle * Math.sin(Math.PI / forms.size())) * 1.15F);
        }
        float x = centerX + Mth.cos(angle(index)) * middle;
        float y = centerY + Mth.sin(angle(index)) * middle;
        int half = Math.round(room / 2 * (1 + 0.08F * up));
        int x0 = Math.round(x) - half;
        int y0 = Math.round(y) - half;
        float scale = half * 1.94F / FormFigure.HEIGHT;
        if (form.equals(active) || index == pointed) {
            AuraPainter.preview(g, form.auraColor(), x0 + half, y0 + half * 2 - Math.round(scale * 0.12F), scale * 0.86F,
                    x0 - 8, y0 - 16, x0 + half * 2 + 8, y0 + half * 2);
        }
        FormFigure.draw(g, minecraft.player, form, sway(index + 1), scale, x0, y0, x0 + half * 2, y0 + half * 2);

        // Signs sit in the outer corners, clear of the figure.
        float corner = forms.size() == 1 ? 0.55F : Math.min(0.55F, TURN / forms.size() / 2 - 8 / size);
        // The number is in the upper corner on both sides.
        float side = Mth.cos(angle(index)) < -0.01F ? -corner : corner;
        if (forms.size() > 1) {
            float a = angle(index) - side;
            g.centeredText(font, Integer.toString(index + 1), Math.round(centerX + Mth.cos(a) * (size - 10)),
                    Math.round(centerY + Mth.sin(a) * (size - 10)) - 4, ClassicUi.MUTED);
        }
        if (form.equals(selected)) {
            float a = angle(index) + side;
            PixelIcon.CHECK.draw(g, Math.round(centerX + Mth.cos(a) * (size - 10)) - 3,
                    Math.round(centerY + Mth.sin(a) * (size - 10)) - 3, ClassicUi.GOLD);
        }
    }

    private void drawText(GuiGraphicsExtractor g, PlayerForm shown, PlayerForm active, PlayerForm selected) {
        int y = centerY + radius + 9;
        Component name;
        Component detail;
        Component hint;
        var descend = ModKeyMappings.DESCEND.getTranslatedKeyMessage();
        var ascend = ModKeyMappings.SUPER_SAIYAN.getTranslatedKeyMessage();
        if (shown == null) {
            name = Component.translatable("screen.dragonblocksuper.profile.base");
            detail = Component.translatable(KEY + "base_power");
            hint = Component.translatable(KEY + (active == null ? "active" : "revert_click"), descend);
        } else {
            name = Component.translatable(KEY + "name", Component.translatable(shown.translationKey()),
                    Math.round(PlayerForms.mastery(minecraft.player, shown) * 100));
            detail = power(shown);
            hint = shown.equals(active) ? Component.translatable(KEY + "revert", descend)
                    : Component.translatable(KEY + (shown.equals(selected) ? "hold" : "hint"), ascend);
        }
        ClassicUi.centered(g, font, name, centerX, y, width - 8,
                shown == null ? ClassicUi.CYAN : ClassicUi.shade(AuraMesh.lighten(shown.auraColor(), 0.25F), 1.0F));
        ClassicUi.centered(g, font, detail, centerX, y + 10, width - 8, ClassicUi.TEXT);
        ClassicUi.centered(g, font, hint, centerX, y + 20, width - 8, ClassicUi.MUTED);
    }

    /** What a form does for the player now, in one line. */
    public static Component power(PlayerForm form) {
        var power = form.power(PlayerForms.mastery(Minecraft.getInstance().player, form));
        return Component.translatable(KEY + "power", multiplier(power), taken(power), speed(power));
    }

    public static String multiplier(PlayerForm.Power power) {
        return String.format(Locale.ROOT, "×%.2f", power.damage());
    }

    public static String taken(PlayerForm.Power power) {
        return String.format(Locale.ROOT, "%+d%%", Math.round((1 / power.toughness() - 1) * 100));
    }

    public static String speed(PlayerForm.Power power) {
        return String.format(Locale.ROOT, "%+d%%", Math.round(power.speedBonus() * 100));
    }

    /** The middle of a form's part of the wheel. Two forms stand side by side, otherwise the first is at the top. */
    private float angle(int index) {
        return (forms.size() == 2 ? Mth.PI : -Mth.HALF_PI) + index * TURN / forms.size();
    }

    private int regionAt(double x, double y) {
        double distance = Math.sqrt(x * x + y * y);
        if (distance <= radius * HUB + 2) {
            return BASE;
        }
        // A little past the edge still counts, so a quick flick is enough.
        if (distance > radius * 1.2) {
            return NOTHING;
        }
        double turned = Math.atan2(y, x) - angle(0) + Math.PI / forms.size();
        return Math.min(forms.size() - 1, (int) (Mth.positiveModulo(turned, TURN) / (TURN / forms.size())));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        int region = forms.isEmpty() || event.button() != 0 ? NOTHING
                : regionAt(event.x() - centerX, event.y() - centerY);
        if (region != NOTHING) {
            choose(region);
        }
        return region != NOTHING;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!forms.isEmpty()) {
            int key = event.key();
            int step = key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_DOWN ? 1
                    : key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_UP ? -1 : 0;
            if (step != 0) {
                // Base comes round after the last form.
                focus(keyboard == NOTHING ? (step > 0 ? 0 : forms.size() - 1)
                        : Math.floorMod(keyboard + 1 + step, forms.size() + 1) - 1);
                return true;
            }
            int number = key - GLFW.GLFW_KEY_1;
            if (number >= 0 && number < forms.size()) {
                focus(number);
                return true;
            }
            if (event.isSelection() && keyboard != NOTHING && getFocused() == null) {
                choose(keyboard);
                return true;
            }
        }
        if (ModKeyMappings.OPEN_FORM_MENU.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    private void focus(int index) {
        setFocused(null);
        keyboard = index;
        minecraft.getNarrator().saySystemNow(Component.translatable(index == BASE
                ? "screen.dragonblocksuper.profile.base" : forms.get(index).translationKey()));
    }

    private void choose(int region) {
        if (region == BASE) {
            if (PlayerForms.active(minecraft.player).isEmpty()) {
                return;
            }
            ClientPacketDistributor.sendToServer(new PowerControlPayload(PowerControlPayload.Action.DESCEND));
        } else {
            ClientPacketDistributor.sendToServer(new FormSelectionPayload(forms.get(region).id()));
        }
        onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** A part of a ring whose curved edges fade over half a unit, so they look round at any size. */
    private void smooth(AuraMesh.Sink sink, float from, float to, float gap, float inner, float outer, int in, int out) {
        ring(sink, from, to, gap, outer, outer + 0.5F, out, out & 0xFFFFFF);
        if (inner > 0) {
            ring(sink, from, to, gap, inner - 0.5F, inner, in & 0xFFFFFF, in);
        }
        ring(sink, from, to, gap, inner, outer, in, out);
    }

    /** @param gap space kept free along both straight sides, the same at every distance from the middle */
    private void ring(AuraMesh.Sink sink, float from, float to, float gap, float inner, float outer, int in, int out) {
        int steps = Math.max(1, Math.round((to - from) / TURN * 96));
        float innerGap = inner > 0 ? gap / inner : 0;
        float outerGap = gap / outer;
        for (int i = 0; i < steps; i++) {
            float a = i / (float) steps;
            float b = (i + 1) / (float) steps;
            point(sink, Mth.lerp(a, from + innerGap, to - innerGap), inner, in);
            point(sink, Mth.lerp(a, from + outerGap, to - outerGap), outer, out);
            point(sink, Mth.lerp(b, from + outerGap, to - outerGap), outer, out);
            point(sink, Mth.lerp(b, from + innerGap, to - innerGap), inner, in);
        }
    }

    private void point(AuraMesh.Sink sink, float angle, float distance, int argb) {
        sink.vertex(centerX + (float) Math.cos(angle) * distance, centerY + (float) Math.sin(angle) * distance, 0, argb);
    }

    private static int argb(int rgb, float alpha) {
        return Math.round(Mth.clamp(alpha, 0, 1) * 255) << 24 | rgb & 0xFFFFFF;
    }

    private static int mix(int from, int to, float amount) {
        float t = Mth.clamp(amount, 0, 1);
        int r = Math.round(Mth.lerp(t, from >> 16 & 255, to >> 16 & 255));
        int green = Math.round(Mth.lerp(t, from >> 8 & 255, to >> 8 & 255));
        int b = Math.round(Mth.lerp(t, from & 255, to & 255));
        return 0xFF000000 | r << 16 | green << 8 | b;
    }
}
