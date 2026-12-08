package com.alex2k.dragonblocksuper.client.screen;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.network.CreateCharacterPayload;
import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.Race;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class CharacterCreatorScreen extends Screen {
    private static final String KEY = "screen.dragonblocksuper.creator.";
    private Race race = Race.HUMAN;
    private String hairStyle = CharacterAppearance.SPIKY_HAIR;
    private Aura aura = Aura.BLUE;

    public CharacterCreatorScreen() {
        super(Component.translatable(KEY + "title"));
    }

    @SubscribeEvent
    public static void openWhenReady(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen == null && minecraft.player != null
                && minecraft.player.hasData(ModAttachments.CHARACTER_APPEARANCE)
                && !minecraft.player.getData(ModAttachments.CHARACTER_APPEARANCE).created()) {
            minecraft.setScreen(new CharacterCreatorScreen());
        }
    }

    @Override
    protected void init() {
        int x = width / 2 - 28;
        int y = height / 2 - 45;
        addRenderableWidget(CycleButton.builder(
                        (Race value) -> Component.translatable(KEY + "race." + value.name().toLowerCase(Locale.ROOT)), race)
                .withValues(Race.values())
                .create(x, y, 132, 20, Component.translatable(KEY + "race"),
                        (button, value) -> race = value));
        addRenderableWidget(CycleButton.builder(
                        (String value) -> Component.translatable(KEY + "hair." + value), hairStyle)
                .withValues(CharacterAppearance.SPIKY_HAIR)
                .create(x, y + 24, 132, 20, Component.translatable(KEY + "hair"),
                        (button, value) -> hairStyle = value));
        addRenderableWidget(CycleButton.builder(Aura::label, aura)
                .withValues(Aura.values())
                .create(x, y + 48, 132, 20, Component.translatable(KEY + "aura"),
                        (button, value) -> aura = value));
        addRenderableWidget(Button.builder(Component.translatable(KEY + "confirm"),
                        button -> ClientPacketDistributor.sendToServer(
                                new CreateCharacterPayload(race.ordinal(), hairStyle, aura.rgb)))
                .bounds(x, y + 78, 132, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = width / 2;
        int y = height / 2;
        graphics.fill(x - 113, y - 76, x + 113, y + 63, 0xEA131821);
        graphics.centeredText(font, title, x, y - 66, 0xFFFFFFFF);
        if (minecraft.player != null) {
            InventoryScreen.renderEntityInInventoryFollowsAngle(
                    graphics, x - 106, y - 50, x - 36, y + 53, 35, 0.0F, 0.5F, 0.0F, minecraft.player);
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void tick() {
        if (minecraft.player == null || minecraft.player.getData(ModAttachments.CHARACTER_APPEARANCE).created()) {
            onClose();
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private enum Aura {
        BLUE(CharacterAppearance.DEFAULT_AURA_COLOR),
        WHITE(0xFFFFFF),
        GOLD(0xFFC449),
        RED(0xFF535C),
        GREEN(0x65E978),
        PURPLE(0xBF79FF);

        private final int rgb;

        Aura(int rgb) {
            this.rgb = rgb;
        }

        private Component label() {
            return Component.translatable(KEY + "aura." + name().toLowerCase(Locale.ROOT)).withColor(rgb);
        }
    }
}
