package com.alex2k.dragonblocksuper.client.screen;

import com.alex2k.dragonblocksuper.client.FormRadialScreen;
import com.alex2k.dragonblocksuper.client.data.ClientPlayerData;
import com.alex2k.dragonblocksuper.client.input.ModKeyMappings;
import com.alex2k.dragonblocksuper.network.RedeemAttributePayload;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.alex2k.dragonblocksuper.player.data.Race;
import com.alex2k.dragonblocksuper.player.progression.AttributeProgressionService;
import com.alex2k.dragonblocksuper.player.progression.AttributeType;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.alex2k.dragonblocksuper.technique.ModKiTechniques;
import java.util.EnumMap;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class CharacterScreen extends Screen {
    private static final String KEY = "screen.dragonblocksuper.profile.";
    private static final int PANEL_WIDTH = 306;
    private static final int PANEL_HEIGHT = 184;
    private static final int SIDEBAR_WIDTH = 106;
    private static final int ROW_HEIGHT = 19;
    private static final int TEXT = 0xFFF4F6FA;
    private static final int MUTED = 0xFFACBDD2;
    private static final int GOLD = 0xFFFFC46B;

    private enum Tab { STATS, ABILITIES }

    private final EnumMap<AttributeType, Button> upgradeButtons = new EnumMap<>(AttributeType.class);
    private Tab tab = Tab.STATS;
    private Button formsButton;
    private int left;
    private int top;
    private float playerRotation;

    public CharacterScreen() {
        super(Component.translatable(KEY + "title"));
    }

    @Override
    protected void init() {
        left = (width - PANEL_WIDTH) / 2;
        top = (height - PANEL_HEIGHT) / 2;
        upgradeButtons.clear();
        formsButton = null;

        int contentX = left + SIDEBAR_WIDTH + 8;
        addTab(Tab.STATS, contentX);
        addTab(Tab.ABILITIES, contentX + 94);
        if (tab == Tab.STATS) {
            for (AttributeType attribute : AttributeType.values()) {
                Button button = Button.builder(Component.literal("+"), pressed ->
                                ClientPacketDistributor.sendToServer(new RedeemAttributePayload(attribute)))
                        .bounds(left + PANEL_WIDTH - 27, statY(attribute), 18, 18)
                        .createNarration(ignored -> Component.translatable(
                                KEY + "upgrade", attributeName(attribute),
                                AttributeProgressionService.upgradeCost(ClientPlayerData.getAttribute(attribute))))
                        .build();
                upgradeButtons.put(attribute, addRenderableWidget(button));
            }
        } else {
            formsButton = addRenderableWidget(Button.builder(Component.translatable(KEY + "open_forms"),
                            pressed -> minecraft.setScreen(new FormRadialScreen()))
                    .bounds(contentX, top + 155, 130, 18)
                    .build());
        }
        refreshButtons();
    }

    private void addTab(Tab page, int x) {
        Button button = addRenderableWidget(Button.builder(
                        Component.translatable(KEY + page.name().toLowerCase(Locale.ROOT)), pressed -> {
                            tab = page;
                            rebuildWidgets();
                        })
                .bounds(x, top + 34, 88, 20)
                .build());
        button.active = page != tab;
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
            int value = ClientPlayerData.getAttribute(attribute);
            long cost = AttributeProgressionService.upgradeCost(value);
            button.active = value < AttributeProgressionService.MAX_TRAINING_RANK
                    && ClientPlayerData.getTrainingPoints() >= cost;
            var tooltip = (value >= AttributeProgressionService.MAX_TRAINING_RANK
                    ? Component.translatable(KEY + "max_rank")
                    : Component.translatable(KEY + "upgrade", attributeName(attribute), cost))
                    .append("\n").append(Component.translatable(
                            KEY + "effect." + attribute.name().toLowerCase(Locale.ROOT)));
            if ((attribute == AttributeType.SPIRIT || attribute == AttributeType.CONTROL) && value < AttributeProgressionService.MAX_TRAINING_RANK) {
                int spirit = ClientPlayerData.getSpirit() + (attribute == AttributeType.SPIRIT ? 1 : 0);
                int control = ClientPlayerData.getControl() + (attribute == AttributeType.CONTROL ? 1 : 0);
                tooltip.append("\n").append(Component.translatable("screen.dragonblocksuper.control_upgrade",
                        ClientPlayerData.getMaxKi(), PlayerStatCalculator.getMaxKi(spirit, control)));
            }
            button.setTooltip(Tooltip.create(tooltip));
        });
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0xA90A0D15);
        graphics.fill(left - 1, top - 1, left + PANEL_WIDTH + 1, top + PANEL_HEIGHT + 1, 0xFF49627C);
        graphics.fill(left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, 0xFF111B29);
        graphics.fill(left, top, left + PANEL_WIDTH, top + 28, 0xFF223650);
        graphics.fill(left, top + 27, left + PANEL_WIDTH, top + 28, 0xFFFFAE52);
        graphics.fill(left, top + 28, left + SIDEBAR_WIDTH, top + PANEL_HEIGHT, 0xFF18273A);

        graphics.text(font, title, left + 9, top + 10, TEXT);
        drawRight(graphics, Component.translatable(KEY + "balance", ClientPlayerData.getTrainingPoints()),
                left + PANEL_WIDTH - 9, top + 10, GOLD);
        drawSidebar(graphics, partialTick);
        if (tab == Tab.STATS) {
            drawStats(graphics);
        } else {
            drawAbilities(graphics);
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void drawSidebar(GuiGraphicsExtractor graphics, float partialTick) {
        var player = minecraft.player;
        if (player == null) {
            return;
        }

        int center = left + SIDEBAR_WIDTH / 2;
        graphics.fill(left + 8, top + 34, left + SIDEBAR_WIDTH - 8, top + 127, 0xFF0E1725);
        var renderState = minecraft.getEntityRenderDispatcher().extractEntity(player, partialTick);
        playerRotation += partialTick * 0.5F;
        Quaternionf rotation = new Quaternionf().rotationXYZ(
                (float) Math.PI, (float) Math.toRadians(playerRotation), 0.0F);
        graphics.entity(renderState, 35.0F, new Vector3f(0.0F, 0.95F, 0.0F), rotation, null,
                left + 8, top + 34, left + SIDEBAR_WIDTH - 8, top + 127);

        drawSidebarText(graphics, player.getName(), center, top + 132, TEXT);
        var race = Component.translatable("screen.dragonblocksuper.creator.race."
                + ClientPlayerData.getRace().name().toLowerCase(Locale.ROOT));
        drawSidebarText(graphics, Component.translatable(KEY + "identity", race, ClientPlayerData.getLevel()),
                center, top + 145, MUTED);
        var form = PlayerForms.active(player).map(active -> Component.translatable(active.translationKey()))
                .orElseGet(() -> Component.translatable(KEY + "base"));
        drawSidebarText(graphics, form, center, top + 157, MUTED);
        drawSidebarText(graphics, Component.translatable(KEY + "ki", ClientPlayerData.getCurrentKi(),
                ClientPlayerData.getMaxKi()), center, top + 169, GOLD);
    }

    private void drawSidebarText(GuiGraphicsExtractor graphics, Component text, int center, int y, int color) {
        graphics.centeredText(font, font.plainSubstrByWidth(text.getString(), SIDEBAR_WIDTH - 10), center, y, color);
    }

    private void drawStats(GuiGraphicsExtractor graphics) {
        int balance = ClientPlayerData.getTrainingPoints();
        int contentX = left + SIDEBAR_WIDTH + 8;
        for (AttributeType attribute : AttributeType.values()) {
            int y = statY(attribute);
            int value = ClientPlayerData.getAttribute(attribute);
            long cost = AttributeProgressionService.upgradeCost(value);
            graphics.fill(contentX, y, left + PANEL_WIDTH - 30, y + 18, 0xFF1C2C41);
            graphics.text(font, attributeName(attribute), contentX + 4, y + 5, TEXT);
            drawRight(graphics, Component.literal(Integer.toString(value)), contentX + 90, y + 5, TEXT);
            boolean capped = value >= AttributeProgressionService.MAX_TRAINING_RANK;
            drawRight(graphics, capped ? Component.translatable(KEY + "max_rank") : Component.translatable(KEY + "cost", cost),
                    left + PANEL_WIDTH - 34, y + 5, !capped && balance >= cost ? GOLD : MUTED);
        }
    }

    private void drawAbilities(GuiGraphicsExtractor graphics) {
        var blast = ModKiTechniques.BASIC_KI_BLAST;
        drawAbility(graphics, 62, "blast", Component.translatable(KEY + "blast_details",
                ModKeyMappings.USE_TECHNIQUE_1.getTranslatedKeyMessage(), blast.kiCost()));
        drawAbility(graphics, 92, "charge", Component.translatable(KEY + "charge_details",
                ModKeyMappings.CHARGE_KI.getTranslatedKeyMessage(), ModKeyMappings.RAISE_RELEASE.getTranslatedKeyMessage(),
                ModKeyMappings.LOWER_RELEASE.getTranslatedKeyMessage()));
        if (minecraft.player != null) {
            int count = PlayerForms.unlocked(minecraft.player).size();
            Component forms;
            if (ClientPlayerData.getRace() == Race.SAIYAN
                    && !PlayerForms.isUnlocked(minecraft.player, PlayerForms.SUPER_SAIYAN.id())) {
                forms = Component.translatable(KEY + "unlock_super_saiyan", PlayerForms.SUPER_SAIYAN_LEVEL);
            } else if (ClientPlayerData.getRace() == Race.SAIYAN
                    && !PlayerForms.isUnlocked(minecraft.player, PlayerForms.SUPER_SAIYAN_2.id())) {
                forms = Component.translatable(KEY + "unlock_super_saiyan_2", PlayerForms.SUPER_SAIYAN_2_LEVEL,
                        PlayerForms.SUPER_SAIYAN_SECONDS_FOR_NEXT_FORM);
            } else {
                forms = count == 0 ? Component.translatable("screen.dragonblocksuper.forms.empty")
                        : Component.translatable(KEY + "forms_details", count, ModKeyMappings.SUPER_SAIYAN.getTranslatedKeyMessage());
            }
            drawAbility(graphics, 122, "forms", forms);
        }
    }

    private void drawAbility(GuiGraphicsExtractor graphics, int offset, String name, Component detail) {
        int x = left + SIDEBAR_WIDTH + 8;
        int y = top + offset;
        graphics.fill(x, y, left + PANEL_WIDTH - 9, y + 27, 0xFF1C2C41);
        graphics.text(font, Component.translatable(KEY + name), x + 5, y + 4, TEXT);
        graphics.text(font, font.plainSubstrByWidth(detail.getString(), PANEL_WIDTH - SIDEBAR_WIDTH - 27),
                x + 5, y + 15, MUTED);
    }

    private void drawRight(GuiGraphicsExtractor graphics, Component text, int right, int y, int color) {
        graphics.text(font, text, right - font.width(text), y, color);
    }

    private int statY(AttributeType attribute) {
        return top + 62 + attribute.ordinal() * ROW_HEIGHT;
    }

    private static Component attributeName(AttributeType attribute) {
        return Component.translatable(KEY + "attribute." + attribute.name().toLowerCase(Locale.ROOT));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
