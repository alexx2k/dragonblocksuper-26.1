package com.alex2k.dragonblocksuper.client.screen;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.aura.AuraPainter;
import com.alex2k.dragonblocksuper.client.gui.ClassicButton;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.client.gui.PixelIcon;
import com.alex2k.dragonblocksuper.client.renderer.PlayerHairLayer;
import com.alex2k.dragonblocksuper.network.CreateCharacterPayload;
import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import com.alex2k.dragonblocksuper.player.data.HairColor;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.Race;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class CharacterCreatorScreen extends Screen {
    private static final String KEY = "screen.dragonblocksuper.creator.";
    private static final int PANEL_WIDTH = 308;
    private static final int PANEL_HEIGHT = 232;
    private static final int OPTIONS_X = 124;
    private static final int OPTIONS_WIDTH = 174;

    private final List<ClassicButton> raceButtons = new ArrayList<>();
    private final List<ClassicButton> hairColorButtons = new ArrayList<>();
    private final List<ClassicButton> auraButtons = new ArrayList<>();
    private Race race = Race.SAIYAN;
    private String hairStyle = CharacterAppearance.SPIKY_HAIR;
    private Aura aura = Aura.BLUE;
    private HairColor hairColor = HairColor.BLACK;
    private int left;
    private int top;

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
        left = (width - PANEL_WIDTH) / 2;
        top = (height - PANEL_HEIGHT) / 2;
        raceButtons.clear();
        hairColorButtons.clear();
        auraButtons.clear();
        int x = left + OPTIONS_X;

        for (Race value : Race.values()) {
            var button = new ClassicButton(x + value.ordinal() * 89, top + 36, 85, 18,
                    Component.translatable(KEY + "race." + value.name().toLowerCase(Locale.ROOT)),
                    ClassicButton.Style.CHOICE, pressed -> {
                        race = value;
                        showSelection();
                    }, message -> narration("race", value == race, message.get()));
            raceButtons.add(addRenderableWidget(button));
        }

        // Only one hair style exists, so it is shown as the current choice.
        var hair = new ClassicButton(x, top + 68, 85, 18, Component.translatable(KEY + "hair." + hairStyle),
                ClassicButton.Style.CHOICE, pressed -> hairStyle = CharacterAppearance.SPIKY_HAIR,
                message -> narration("hair", true, message.get()));
        hair.setSelected(true);
        addRenderableWidget(hair);

        for (HairColor value : HairColor.values()) {
            var button = new ClassicButton(x + value.ordinal() * 30, top + 100, 24, 22, Component.empty(),
                    ClassicButton.Style.CHOICE, pressed -> {
                        hairColor = value;
                        showSelection();
                    }, message -> narration("hair_color", value == hairColor, label(value).copy()));
            button.setTooltip(Tooltip.create(label(value)));
            hairColorButtons.add(addRenderableWidget(button));
        }

        for (Aura value : Aura.values()) {
            var button = new ClassicButton(x + value.ordinal() * 30, top + 136, 24, 22, Component.empty(),
                    ClassicButton.Style.CHOICE, pressed -> {
                        aura = value;
                        showSelection();
                    }, message -> narration("aura", value == aura, value.label().copy()));
            button.setTooltip(Tooltip.create(value.label()));
            auraButtons.add(addRenderableWidget(button));
        }

        addRenderableWidget(new ClassicButton(x, top + 202, OPTIONS_WIDTH, 22,
                Component.translatable(KEY + "confirm"), ClassicButton.Style.PRIMARY,
                button -> ClientPacketDistributor.sendToServer(
                        new CreateCharacterPayload(race.ordinal(), hairStyle, hairColor.rgb(), aura.rgb))));
        showSelection();
    }

    private static net.minecraft.network.chat.MutableComponent narration(String group, boolean selected,
                                                                         net.minecraft.network.chat.MutableComponent value) {
        var text = Component.translatable(KEY + group).append(": ").append(value);
        return selected ? text.append(", ").append(Component.translatable(KEY + "selected")) : text;
    }

    private void showSelection() {
        for (int i = 0; i < raceButtons.size(); i++) {
            raceButtons.get(i).setSelected(i == race.ordinal());
        }
        for (int i = 0; i < hairColorButtons.size(); i++) {
            hairColorButtons.get(i).setSelected(i == hairColor.ordinal());
        }
        for (int i = 0; i < auraButtons.size(); i++) {
            auraButtons.get(i).setSelected(i == aura.ordinal());
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        g.fill(0, 0, width, height, ClassicUi.DIM);
        ClassicUi.panel(g, left, top, PANEL_WIDTH, PANEL_HEIGHT);
        ClassicUi.header(g, left, top, PANEL_WIDTH);
        ClassicUi.inset(g, left + 8, top + 24, 108, 200);
        g.fill(left + 30, top + 188, left + 94, top + 191, ClassicUi.shade(aura.rgb, 1.0F));
        g.fill(left + 38, top + 191, left + 86, top + 193, ClassicUi.shade(aura.rgb, 0.55F));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        ClassicUi.centered(g, font, title, left + PANEL_WIDTH / 2, top + 7, PANEL_WIDTH - 16, ClassicUi.TEXT);
        AuraPainter.preview(g, aura.rgb, left + 62, top + 187, 52.0F, left + 9, top + 25, left + 115, top + 223);
        if (minecraft.player != null) {
            drawPreview(g, minecraft.player);
        }
        int x = left + OPTIONS_X;
        g.text(font, Component.translatable(KEY + "race"), x, top + 26, ClassicUi.MUTED);
        g.text(font, Component.translatable(KEY + "hair"), x, top + 58, ClassicUi.MUTED);
        g.text(font, Component.translatable(KEY + "hair_color"), x, top + 90, ClassicUi.MUTED);
        ClassicUi.right(g, font, label(hairColor), x + OPTIONS_WIDTH, top + 90, ClassicUi.TEXT);
        g.text(font, Component.translatable(KEY + "aura"), x, top + 126, ClassicUi.MUTED);
        ClassicUi.right(g, font, aura.label(), x + OPTIONS_WIDTH, top + 126, ClassicUi.TEXT);
        super.extractRenderState(g, mouseX, mouseY, partialTick);

        for (int i = 0; i < hairColorButtons.size(); i++) {
            drawSwatch(g, hairColorButtons.get(i), HairColor.values()[i].rgb(), i == hairColor.ordinal());
        }
        for (int i = 0; i < auraButtons.size(); i++) {
            drawSwatch(g, auraButtons.get(i), Aura.values()[i].rgb, i == aura.ordinal());
        }
        if (race == Race.SAIYAN) {
            drawNote(g, "saiyan_note", x);
        } else {
            drawNote(g, "human_note", x);
        }
    }

    private static void drawSwatch(GuiGraphicsExtractor g, ClassicButton button, int rgb, boolean selected) {
        int x = button.getX();
        int y = button.getY();
        g.fill(x + 4, y + 4, x + 20, y + 17, ClassicUi.shade(rgb, 1.0F));
        if (selected) {
            // A check mark as well as the gold ring, so the choice does not rely on colour.
            PixelIcon.CHECK.draw(g, x + 9, y + 8, ClassicUi.OUTLINE);
            PixelIcon.CHECK.draw(g, x + 8, y + 7, ClassicUi.TEXT);
        }
    }

    /** The player facing forward, wearing the hair colour currently picked. */
    private void drawPreview(GuiGraphicsExtractor g, LivingEntity player) {
        var state = minecraft.getEntityRenderDispatcher().extractEntity(player, 1.0F);
        state.shadowPieces.clear();
        state.outlineColor = 0;
        if (state instanceof LivingEntityRenderState living) {
            living.bodyRot = 180.0F;
            living.yRot = 0.0F;
            living.xRot = -10.0F;
            living.scale = 1.0F;
        }
        state.setRenderData(PlayerHairLayer.PREVIEW_COLOR, hairColor.rgb());
        var tilt = new Quaternionf().rotateX((float) Math.toRadians(10));
        var rotation = new Quaternionf().rotateZ((float) Math.PI).mul(tilt);
        // Sized and placed so the tallest hair stays inside the box. The last value moves the figure down.
        g.entity(state, 62.0F, new Vector3f(0.0F, 0.98F, 0.0F), rotation, tilt,
                left + 9, top + 25, left + 115, top + 223);
    }

    private static Component label(HairColor color) {
        return Component.translatable(KEY + "hair_color." + color.name().toLowerCase(Locale.ROOT));
    }

    private void drawNote(GuiGraphicsExtractor g, String key, int x) {
        var lines = font.split(Component.translatable(KEY + key), OPTIONS_WIDTH);
        for (int i = 0; i < Math.min(3, lines.size()); i++) {
            g.text(font, lines.get(i), x, top + 163 + i * 9, ClassicUi.CYAN);
        }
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
            return Component.translatable(KEY + "aura." + name().toLowerCase(Locale.ROOT));
        }
    }
}
