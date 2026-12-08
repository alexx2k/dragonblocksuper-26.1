package com.alex2k.dragonblocksuper.client.screen;

import com.alex2k.dragonblocksuper.client.data.ClientPlayerData;
import com.alex2k.dragonblocksuper.network.RedeemAttributePayload;
import com.alex2k.dragonblocksuper.player.progression.AttributeType;
import com.alex2k.dragonblocksuper.player.progression.AttributeXpCalculator;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class CharacterScreen extends Screen {

    private float playerRotation = 0.0F;

    private Button strengthButton;
    private Button vitalityButton;
    private Button spiritButton;
    private Button agilityButton;
    private Button controlButton;
    private Button willpowerButton;

    public CharacterScreen() {
        super(Component.literal("Dragon Block Beyond"));
    }

    @Override
    protected void init() {
        super.init();

        int centerX = this.width / 2;

        int buttonX = centerX + 125;
        int startY = 80;
        int rowSpacing = 24;

        strengthButton = addPlusButton(
                buttonX,
                startY,
                AttributeType.STRENGTH
        );

        vitalityButton = addPlusButton(
                buttonX,
                startY + rowSpacing,
                AttributeType.VITALITY
        );

        spiritButton = addPlusButton(
                buttonX,
                startY + rowSpacing * 2,
                AttributeType.SPIRIT
        );

        agilityButton = addPlusButton(
                buttonX,
                startY + rowSpacing * 3,
                AttributeType.AGILITY
        );

        controlButton = addPlusButton(
                buttonX,
                startY + rowSpacing * 4,
                AttributeType.CONTROL
        );
        updateControlButton();

        willpowerButton = addPlusButton(
                buttonX,
                startY + rowSpacing * 5,
                AttributeType.WILLPOWER
        );
    }

    private Button addPlusButton(
            int x,
            int y,
            AttributeType type
    ) {
        Button button = Button.builder(
                        Component.literal("+"),
                        pressed ->
                                ClientPacketDistributor.sendToServer(
                                        new RedeemAttributePayload(type)
                                )
                )
                .bounds(x, y, 20, 20)
                .build();

        this.addRenderableWidget(button);

        return button;
    }

    @Override
    public void tick() {
        super.tick();

        strengthButton.active = canUpgrade(
                ClientPlayerData.getStrength(),
                ClientPlayerData.getStrengthXp()
        );

        vitalityButton.active = canUpgrade(
                ClientPlayerData.getVitality(),
                ClientPlayerData.getVitalityXp()
        );

        spiritButton.active = canUpgrade(
                ClientPlayerData.getSpirit(),
                ClientPlayerData.getSpiritXp()
        );

        agilityButton.active = canUpgrade(
                ClientPlayerData.getAgility(),
                ClientPlayerData.getAgilityXp()
        );

        updateControlButton();

        willpowerButton.active = canUpgrade(
                ClientPlayerData.getWillpower(),
                ClientPlayerData.getWillpowerXp()
        );
    }

    private void updateControlButton() {
        int control = ClientPlayerData.getControl();
        controlButton.active = canUpgrade(control, ClientPlayerData.getControlXp());
        controlButton.setTooltip(Tooltip.create(Component.translatable(
                "screen.dragonblocksuper.control_upgrade",
                ClientPlayerData.getMaxKi(),
                PlayerStatCalculator.getMaxKi(ClientPlayerData.getSpirit(), control + 1)
        )));
    }

    private boolean canUpgrade(int attributeValue, int xp) {
        return xp >= AttributeXpCalculator.getRequiredXp(attributeValue);
    }

    @Override
    public void extractRenderState(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        super.extractRenderState(
                graphics,
                mouseX,
                mouseY,
                partialTick
        );

        int centerX = this.width / 2;

        drawPlayerModel(
                graphics,
                centerX,
                partialTick
        );

        graphics.centeredText(
                this.font,
                Component.literal("Dragon Block Beyond"),
                centerX,
                30,
                0xFFFFFFFF
        );

        graphics.centeredText(
                this.font,
                Component.literal(
                        "Level: " + ClientPlayerData.getLevel()
                ),
                centerX + 70,
                50,
                0xFFFFFFFF
        );

        int labelX = centerX + 10;
        int attributeWidth = 110;

        int startY = 86;
        int rowSpacing = 24;

        renderAttributeRow(
                graphics,
                mouseX,
                mouseY,
                labelX,
                startY,
                attributeWidth,
                "Strength",
                ClientPlayerData.getStrength(),
                ClientPlayerData.getStrengthXp()
        );

        renderAttributeRow(
                graphics,
                mouseX,
                mouseY,
                labelX,
                startY + rowSpacing,
                attributeWidth,
                "Vitality",
                ClientPlayerData.getVitality(),
                ClientPlayerData.getVitalityXp()
        );

        renderAttributeRow(
                graphics,
                mouseX,
                mouseY,
                labelX,
                startY + rowSpacing * 2,
                attributeWidth,
                "Spirit",
                ClientPlayerData.getSpirit(),
                ClientPlayerData.getSpiritXp()
        );

        renderAttributeRow(
                graphics,
                mouseX,
                mouseY,
                labelX,
                startY + rowSpacing * 3,
                attributeWidth,
                "Agility",
                ClientPlayerData.getAgility(),
                ClientPlayerData.getAgilityXp()
        );

        renderAttributeRow(
                graphics,
                mouseX,
                mouseY,
                labelX,
                startY + rowSpacing * 4,
                attributeWidth,
                "Control",
                ClientPlayerData.getControl(),
                ClientPlayerData.getControlXp()
        );

        renderAttributeRow(
                graphics,
                mouseX,
                mouseY,
                labelX,
                startY + rowSpacing * 5,
                attributeWidth,
                "Willpower",
                ClientPlayerData.getWillpower(),
                ClientPlayerData.getWillpowerXp()
        );

        graphics.centeredText(
                this.font,
                Component.literal(
                        "Ki: "
                                + ClientPlayerData.getCurrentKi()
                                + " / "
                                + ClientPlayerData.getMaxKi()
                ),
                centerX + 70,
                startY + rowSpacing * 6 + 10,
                0xFFFFFFFF
        );
    }

    private void drawPlayerModel(
            GuiGraphicsExtractor graphics,
            int centerX,
            float partialTick
    ) {
        Minecraft minecraft = Minecraft.getInstance();

        if (minecraft.player == null) {
            return;
        }

        var renderState = minecraft.getEntityRenderDispatcher()
                .extractEntity(
                        minecraft.player,
                        partialTick
                );

        playerRotation += partialTick * 0.5F;

        Quaternionf rotation = new Quaternionf()
                .rotationXYZ(
                        (float) Math.toRadians(180.0F),
                        (float) Math.toRadians(playerRotation),
                        0.0F
                );

        graphics.entity(
                renderState,
                60.0F,
                new Vector3f(0.0F, 1F, 0.0F),
                rotation,
                null,
                centerX - 160,
                55,
                centerX - 30,
                225
        );
    }

    private void renderAttributeRow(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            int x,
            int y,
            int width,
            String name,
            int value,
            int xp
    ) {
        int requiredXp = AttributeXpCalculator.getRequiredXp(value);

        boolean hovered =
                mouseX >= x &&
                        mouseX < x + width &&
                        mouseY >= y - 4 &&
                        mouseY < y + 16;

        if (!hovered) {
            graphics.text(
                    this.font,
                    Component.literal(name + ": " + value),
                    x,
                    y,
                    0xFFFFFFFF
            );

            return;
        }

        renderXpBar(
                graphics,
                x,
                y - 2,
                width,
                13,
                xp,
                requiredXp
        );
    }

    private void renderXpBar(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            int width,
            int height,
            int xp,
            int requiredXp
    ) {
        int background = 0xFF202020;
        int fill = 0xFF4C9BE8;
        int border = 0xFF000000;

        graphics.fill(
                x,
                y,
                x + width,
                y + height,
                border
        );

        graphics.fill(
                x + 1,
                y + 1,
                x + width - 1,
                y + height - 1,
                background
        );

        float progress = Math.min(
                (float) xp / requiredXp,
                1.0F
        );

        int fillWidth = Math.round(
                (width - 2) * progress
        );

        graphics.fill(
                x + 1,
                y + 1,
                x + 1 + fillWidth,
                y + height - 1,
                fill
        );

        String text = xp + " / " + requiredXp;

        graphics.centeredText(
                this.font,
                Component.literal(text),
                x + width / 2,
                y + 2,
                0xFFFFFFFF
        );
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}