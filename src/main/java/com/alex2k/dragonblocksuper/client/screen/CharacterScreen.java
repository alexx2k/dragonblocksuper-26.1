package com.alex2k.dragonblocksuper.client.screen;

import com.alex2k.dragonblocksuper.client.FormRadialScreen;
import com.alex2k.dragonblocksuper.client.data.ClientPlayerData;
import com.alex2k.dragonblocksuper.client.gui.ClassicButton;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.client.gui.PixelIcon;
import com.alex2k.dragonblocksuper.client.input.ModKeyMappings;
import com.alex2k.dragonblocksuper.network.RedeemAttributePayload;
import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.Race;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.alex2k.dragonblocksuper.player.progression.AttributeProgressionService;
import com.alex2k.dragonblocksuper.player.progression.AttributeType;
import com.alex2k.dragonblocksuper.technique.ModKiTechniques;
import java.util.EnumMap;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class CharacterScreen extends Screen {
    private static final String KEY = "screen.dragonblocksuper.profile.";
    // Fits the smallest GUI Minecraft guarantees, 320 by 240 scaled units.
    private static final int PANEL_WIDTH = 312;
    private static final int PANEL_HEIGHT = 224;
    private static final int TABLE_X = 100;
    private static final int TABLE_WIDTH = 208;
    private static final int ROW_Y = 51;
    private static final int ROW_PITCH = 22;
    private static final int ROW_HEIGHT = 21;
    private static final int FOOTER_Y = 183;

    private enum Tab { STATS, ABILITIES }

    private final EnumMap<AttributeType, ClassicButton> upgradeButtons = new EnumMap<>(AttributeType.class);
    private final EnumMap<AttributeType, Long> tooltipState = new EnumMap<>(AttributeType.class);
    private Tab tab = Tab.STATS;
    private ClassicButton formsButton;
    private int left;
    private int top;

    public CharacterScreen() {
        super(Component.translatable(KEY + "title"));
    }

    @Override
    protected void init() {
        left = (width - PANEL_WIDTH) / 2;
        top = (height - PANEL_HEIGHT) / 2;
        upgradeButtons.clear();
        tooltipState.clear();
        formsButton = null;

        addTab(Tab.STATS, left + TABLE_X);
        addTab(Tab.ABILITIES, left + TABLE_X + 106);
        if (tab == Tab.STATS) {
            for (AttributeType attribute : AttributeType.values()) {
                ClassicButton button = new ClassicButton(left + TABLE_X + 187, rowY(attribute) + 1, 19, 19,
                        Component.literal("+"), ClassicButton.Style.NORMAL,
                        pressed -> ClientPacketDistributor.sendToServer(new RedeemAttributePayload(attribute)),
                        ignored -> upgradeMessage(attribute).copy().append(". ")
                                .append(Component.translatable(KEY + "effect." + name(attribute))));
                upgradeButtons.put(attribute, addRenderableWidget(button));
            }
        } else {
            formsButton = addRenderableWidget(new ClassicButton(left + TABLE_X, top + 197, TABLE_WIDTH, 20,
                    Component.translatable(KEY + "open_forms"), ClassicButton.Style.PRIMARY,
                    pressed -> minecraft.setScreen(new FormRadialScreen())));
        }
        refreshButtons();
    }

    private void addTab(Tab page, int x) {
        var button = new ClassicButton(x, top + 22, 102, 16,
                Component.translatable(KEY + page.name().toLowerCase(Locale.ROOT)), ClassicButton.Style.TAB,
                pressed -> {
                    if (tab != page) {
                        tab = page;
                        rebuildWidgets();
                        // Rebuilding drops focus. Put it back on the chosen tab for keyboard users.
                        for (var child : children()) {
                            if (child instanceof ClassicButton tabButton && tabButton.isSelected()) {
                                setFocused(tabButton);
                            }
                        }
                    }
                });
        button.setSelected(page == tab);
        addRenderableWidget(button);
    }

    @Override
    public void tick() {
        refreshButtons();
    }

    private void refreshButtons() {
        if (formsButton != null) {
            formsButton.active = minecraft.player != null && !PlayerForms.unlocked(minecraft.player).isEmpty();
        }
        upgradeButtons.forEach((attribute, button) -> {
            button.setLocked(!affordable(attribute));
            long state = ((long) ClientPlayerData.getAttribute(attribute) << 32) ^ ClientPlayerData.getTrainingPoints();
            Long previous = tooltipState.put(attribute, state);
            if (previous == null || previous != state) {
                button.setTooltip(Tooltip.create(upgradeMessage(attribute)));
            }
        });
    }

    private static boolean capped(AttributeType attribute) {
        return ClientPlayerData.getAttribute(attribute) >= AttributeProgressionService.MAX_TRAINING_RANK;
    }

    private static long cost(AttributeType attribute) {
        return AttributeProgressionService.upgradeCost(ClientPlayerData.getAttribute(attribute));
    }

    private static boolean affordable(AttributeType attribute) {
        return !capped(attribute) && ClientPlayerData.getTrainingPoints() >= cost(attribute);
    }

    private static Component upgradeMessage(AttributeType attribute) {
        if (capped(attribute)) {
            return Component.translatable(KEY + "max_rank");
        }
        if (!affordable(attribute)) {
            return Component.translatable(KEY + "need_more", cost(attribute) - ClientPlayerData.getTrainingPoints());
        }
        return Component.translatable(KEY + "upgrade", attributeName(attribute), cost(attribute));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        g.fill(0, 0, width, height, ClassicUi.DIM);
        ClassicUi.panel(g, left, top, PANEL_WIDTH, PANEL_HEIGHT);
        ClassicUi.header(g, left, top, PANEL_WIDTH);
        // The gold line under the tabs ties the selected tab to its page.
        g.fill(left + TABLE_X, top + 38, left + TABLE_X + TABLE_WIDTH, top + 39, ClassicUi.FRAME_LIGHT);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        var balance = Component.translatable(KEY + "balance", ClientPlayerData.getTrainingPoints());
        ClassicUi.text(g, font, title, left + 8, top + 7, PANEL_WIDTH - 24 - font.width(balance), ClassicUi.TEXT);
        ClassicUi.right(g, font, balance, left + PANEL_WIDTH - 8, top + 7, ClassicUi.GOLD);
        drawIdentity(g, partialTick);
        if (tab == Tab.STATS) {
            drawStats(g, mouseX, mouseY);
        } else {
            drawAbilities(g);
        }
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    private void drawIdentity(GuiGraphicsExtractor g, float partialTick) {
        var player = minecraft.player;
        if (player == null) {
            return;
        }
        int x = left + 6;
        int width = 88;
        int center = x + width / 2;
        ClassicUi.inset(g, x, top + 22, width, 94);
        int aura = player.getExistingData(ModAttachments.CHARACTER_APPEARANCE)
                .orElse(CharacterAppearance.DEFAULT).auraColor();
        g.fill(x + 14, top + 110, x + width - 14, top + 112, ClassicUi.shade(aura, 0.8F));

        var renderState = minecraft.getEntityRenderDispatcher().extractEntity(player, partialTick);
        float turn = (Util.getMillis() % 12000L) / 12000.0F * (float) (Math.PI * 2);
        Quaternionf rotation = new Quaternionf().rotationXYZ((float) Math.PI, turn, 0.0F);
        // Small enough that the tallest transformed hair fits under the top edge.
        g.entity(renderState, 31.0F, new Vector3f(0.0F, 1.22F, 0.0F), rotation, null,
                x + 1, top + 23, x + width - 1, top + 115);

        ClassicUi.centered(g, font, player.getName(), center, top + 120, width, ClassicUi.TEXT);
        var race = Component.translatable("screen.dragonblocksuper.creator.race."
                + ClientPlayerData.getRace().name().toLowerCase(Locale.ROOT));
        ClassicUi.centered(g, font, Component.translatable(KEY + "identity", race, ClientPlayerData.getLevel()),
                center, top + 131, width, ClassicUi.MUTED);
        var active = PlayerForms.active(player).orElse(null);
        ClassicUi.centered(g, font,
                Component.translatable(active == null ? KEY + "base" : active.translationKey()), center, top + 142,
                width, active == null ? ClassicUi.MUTED : ClassicUi.shade(active.auraColor(), 1.0F));

        g.fill(x, top + 153, x + width, top + 154, ClassicUi.FRAME_SHADOW);
        ClassicUi.centered(g, font, Component.translatable(KEY + "ki", ClientPlayerData.getCurrentKi(),
                ClientPlayerData.getMaxKi()), center, top + 159, width, ClassicUi.TEXT);
        int maxKi = Math.max(1, ClientPlayerData.getMaxKi());
        ClassicUi.bar(g, x, top + 169, width, 8, (float) ClientPlayerData.getCurrentKi() / maxKi, aura);
        ClassicUi.centered(g, font, Component.translatable("hud.dragonblocksuper.release",
                        ClientPlayerData.getReleasePercent(), ClientPlayerData.getMaxReleasePercent()),
                center, top + 185, width, ClassicUi.GOLD);
        ClassicUi.releasePips(g, x, top + 196, width, 6, ClientPlayerData.getReleasePercent(),
                ClientPlayerData.getMaxReleasePercent());
    }

    private void drawStats(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x = left + TABLE_X;
        g.text(font, Component.translatable(KEY + "column.stat"), x + 3, top + 41, ClassicUi.MUTED);
        ClassicUi.right(g, font, Component.translatable(KEY + "column.rank"), x + 137, top + 41, ClassicUi.MUTED);
        ClassicUi.right(g, font, Component.translatable(KEY + "column.cost"), x + 183, top + 41, ClassicUi.MUTED);

        AttributeType explained = null;
        for (AttributeType attribute : AttributeType.values()) {
            int y = rowY(attribute);
            boolean hovered = ClassicUi.contains(mouseX, mouseY, x, y, TABLE_WIDTH, ROW_HEIGHT);
            if (hovered || (explained == null && getFocused() == upgradeButtons.get(attribute))) {
                explained = attribute;
            }
            g.fill(x, y, x + TABLE_WIDTH, y + ROW_HEIGHT, hovered ? ClassicUi.ROW_HOVER : ClassicUi.ROW);
            boolean affordable = affordable(attribute);
            g.fill(x, y, x + 2, y + ROW_HEIGHT, affordable ? ClassicUi.GOLD : ClassicUi.FRAME_SHADOW);
            PixelIcon.values()[attribute.ordinal()].draw(g, x + 5, y + 3, ClassicUi.CYAN);
            ClassicUi.text(g, font, attributeName(attribute), x + 15, y + 2, 100, ClassicUi.TEXT);

            var readout = StatReadout.of(attribute);
            var effect = ClassicUi.ellipsize(font, readout.effect(), 110);
            g.text(font, effect, x + 5, y + 12, ClassicUi.MUTED);
            ClassicUi.text(g, font, readout.next(), x + 5 + font.width(effect), y + 12,
                    132 - font.width(effect), ClassicUi.GAIN);

            // Rank and price share a baseline. Locked rows move both up to make room for the lock.
            int valueY = y + (affordable || capped(attribute) ? 7 : 3);
            ClassicUi.right(g, font, Component.literal(Integer.toString(ClientPlayerData.getAttribute(attribute))),
                    x + 137, valueY, ClassicUi.TEXT);
            var price = capped(attribute) ? Component.translatable(KEY + "max_short")
                    : Component.translatable(KEY + "cost", cost(attribute));
            ClassicUi.right(g, font, price, x + 183, valueY,
                    affordable ? ClassicUi.GOLD : capped(attribute) ? ClassicUi.MUTED : ClassicUi.WARNING);
            if (!affordable && !capped(attribute)) {
                PixelIcon.LOCK.draw(g, x + 176, y + 12, ClassicUi.WARNING);
            }
        }
        drawFooter(g, explained);
    }

    private void drawFooter(GuiGraphicsExtractor g, AttributeType attribute) {
        int x = left + TABLE_X;
        int y = top + FOOTER_Y;
        ClassicUi.inset(g, x, y, TABLE_WIDTH, PANEL_HEIGHT - FOOTER_Y - 3);
        if (attribute == null) {
            drawWrapped(g, Component.translatable(KEY + "hint"), x + 4, y + 2, 4, ClassicUi.MUTED);
            return;
        }
        int lines = drawWrapped(g, Component.translatable(KEY + "effect." + name(attribute)), x + 4, y + 2, 2,
                ClassicUi.TEXT);
        var detail = StatReadout.of(attribute).detail();
        if (!detail.getString().isEmpty()) {
            lines += drawWrapped(g, detail, x + 4, y + 2 + lines * 9, 3 - lines, ClassicUi.CYAN);
        }
        if (!affordable(attribute)) {
            ClassicUi.text(g, font, upgradeMessage(attribute), x + 4, y + 2 + lines * 9, TABLE_WIDTH - 8,
                    ClassicUi.WARNING);
        }
    }

    private int drawWrapped(GuiGraphicsExtractor g, Component text, int x, int y, int maxLines, int color) {
        var lines = font.split(text, TABLE_WIDTH - 8);
        int count = Math.min(maxLines, lines.size());
        for (int i = 0; i < count; i++) {
            g.text(font, lines.get(i), x, y + i * 9, color);
        }
        return count;
    }

    private void drawAbilities(GuiGraphicsExtractor g) {
        var blast = ModKiTechniques.BASIC_KI_BLAST;
        drawCard(g, 42, 44, PixelIcon.WILLPOWER, "blast", Component.translatable(KEY + "blast_details",
                ModKeyMappings.USE_TECHNIQUE_1.getTranslatedKeyMessage(), blast.kiCost()), null);
        drawCard(g, 90, 44, PixelIcon.SPIRIT, "charge", Component.translatable(KEY + "charge_details",
                ModKeyMappings.CHARGE_KI.getTranslatedKeyMessage(),
                ModKeyMappings.RAISE_RELEASE.getTranslatedKeyMessage(),
                ModKeyMappings.LOWER_RELEASE.getTranslatedKeyMessage()), null);
        if (minecraft.player == null) {
            return;
        }
        int count = PlayerForms.unlocked(minecraft.player).size();
        Component forms = count == 0 ? Component.translatable("screen.dragonblocksuper.forms.empty")
                : Component.translatable(KEY + "forms_details", count,
                        ModKeyMappings.SUPER_SAIYAN.getTranslatedKeyMessage());
        Component next = null;
        if (ClientPlayerData.getRace() == Race.SAIYAN) {
            if (!PlayerForms.isUnlocked(minecraft.player, PlayerForms.SUPER_SAIYAN.id())) {
                next = Component.translatable(KEY + "unlock_super_saiyan", PlayerForms.SUPER_SAIYAN_LEVEL);
            } else if (!PlayerForms.isUnlocked(minecraft.player, PlayerForms.SUPER_SAIYAN_2.id())) {
                next = Component.translatable(KEY + "unlock_super_saiyan_2", PlayerForms.SUPER_SAIYAN_2_LEVEL,
                        PlayerForms.SUPER_SAIYAN_SECONDS_FOR_NEXT_FORM);
            }
        }
        drawCard(g, 138, 55, PixelIcon.CONTROL, "forms", forms, next);
    }

    private void drawCard(GuiGraphicsExtractor g, int offset, int height, PixelIcon icon, String name,
                          Component detail, Component extra) {
        int x = left + TABLE_X;
        int y = top + offset;
        g.fill(x, y, x + TABLE_WIDTH, y + height, ClassicUi.ROW);
        g.fill(x, y, x + 2, y + height, ClassicUi.CYAN);
        icon.draw(g, x + 6, y + 4, ClassicUi.CYAN);
        ClassicUi.text(g, font, Component.translatable(KEY + name), x + 17, y + 4, TABLE_WIDTH - 21, ClassicUi.TEXT);
        int lines = drawWrapped(g, detail, x + 6, y + 16, 3, ClassicUi.MUTED);
        if (extra != null) {
            drawWrapped(g, extra, x + 6, y + 16 + lines * 9, Math.max(1, (height - 16) / 9 - lines),
                    ClassicUi.GOLD);
        }
    }

    private int rowY(AttributeType attribute) {
        return top + ROW_Y + attribute.ordinal() * ROW_PITCH;
    }

    private static String name(AttributeType attribute) {
        return attribute.name().toLowerCase(Locale.ROOT);
    }

    private static Component attributeName(AttributeType attribute) {
        return Component.translatable(KEY + "attribute." + name(attribute));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
