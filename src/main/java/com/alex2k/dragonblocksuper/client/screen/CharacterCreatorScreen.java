package com.alex2k.dragonblocksuper.client.screen;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.aura.AuraPainter;
import com.alex2k.dragonblocksuper.client.data.ClientPlayerData;
import com.alex2k.dragonblocksuper.client.gui.ClassicButton;
import com.alex2k.dragonblocksuper.client.gui.ClassicSlider;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.client.gui.PixelIcon;
import com.alex2k.dragonblocksuper.client.look.LookTextures;
import com.alex2k.dragonblocksuper.client.look.PlayerLooks;
import com.alex2k.dragonblocksuper.network.CreateCharacterPayload;
import com.alex2k.dragonblocksuper.player.data.Body;
import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import com.alex2k.dragonblocksuper.player.data.CharacterCode;
import com.alex2k.dragonblocksuper.player.data.CharacterParts;
import com.alex2k.dragonblocksuper.player.data.HairColor;
import com.alex2k.dragonblocksuper.player.data.Look;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.Race;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.DoubleToIntFunction;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Makes a character, or changes the look of one that exists. One page per part, picked with the icons along the top, with
 * the character always in view on the left. Every colour starts from a swatch and can be mixed freely.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class CharacterCreatorScreen extends Screen {
    private static final String KEY = "screen.dragonblocksuper.creator.";
    private static final int PANEL_WIDTH = 312;
    private static final int PANEL_HEIGHT = 232;
    private static final int VIEW_X = 8;
    private static final int VIEW_Y = 24;
    private static final int VIEW_WIDTH = 108;
    private static final int VIEW_HEIGHT = 178;
    private static final int PAGE_X = 122;
    private static final int PAGE_WIDTH = 182;
    private static final int PAGE_Y = 50;
    private static final int PAGER_X = 46;
    private static final int BUTTONS_Y = 206;
    private static final int SWATCH_PITCH = 23;
    private static final int HAIR_PER_PAGE = 12;
    private static final int OUTFITS_PER_PAGE = 3;
    private static final float START_TURN = 22;
    private static final int MESSAGE_MILLIS = 3000;

    /** From the import command. The chat screen has to close before this one can open. */
    private static CharacterCode waiting;

    private static final int[] SKIN_TONES =
            {0xFCDCC0, 0xF0B88C, 0xDDA06F, 0xB97A4C, 0x8D5A38, 0x5E3B28, 0x8FCB7C, 0xB9A2D8};
    private static final int[] EYE_COLORS =
            {0x2A2A32, 0x5B3A22, 0x2F6FC4, 0x2E9A5A, 0x2FA6A0, 0x7A4BC0, 0xB8322C, 0xD9962B};
    private static final int[] CLOTH_COLORS =
            {0xEE7322, 0xC23A30, 0x2B4A9E, 0x2B2F3D, 0x7A4BA8, 0x3F8E58, 0xE8E4DA, 0xE2B93C};
    private static final int[] AURA_COLORS =
            {CharacterAppearance.DEFAULT_AURA_COLOR, 0xFFFFFF, 0xFFC449, 0xFF535C, 0x65E978, 0xBF79FF, 0xFF8AD0, 0x4FE3D2};
    private static final int[] HAIR_COLORS = Arrays.stream(HairColor.values()).mapToInt(HairColor::rgb).toArray();

    private enum Page {
        RACE(PixelIcon.RACE), HAIR(PixelIcon.HAIR), FACE(PixelIcon.FACE), BODY(PixelIcon.BODY),
        CLOTHES(PixelIcon.CLOTHES), KI(PixelIcon.KI);

        private final PixelIcon icon;

        Page(PixelIcon icon) {
            this.icon = icon;
        }

        private Component label() {
            return Component.translatable(KEY + "page." + name().toLowerCase(Locale.ROOT));
        }
    }

    private interface Overlay {
        void draw(GuiGraphicsExtractor g);
    }

    /** Pictures that go on top of the buttons. */
    private final List<Overlay> overlays = new ArrayList<>();
    private final List<ClassicButton> swatches = new ArrayList<>();
    private EditBox hexBox;
    private final List<ClassicSlider> sliders = new ArrayList<>();
    private final float[] hsb = new float[3];
    private final boolean editing;
    private Page page;
    private Race race = Race.SAIYAN;
    private CharacterAppearance choice;
    private boolean trimColor;
    private boolean browColor;
    /** Takes the eyebrows back to the colour of the hair. Only there while their colour is being picked. */
    private ClassicButton matchButton;
    /** Which part of a list too long for one page is in view. Follows the choice, unless the arrows were used. */
    private int listPage = -1;
    private int listPages = 1;
    private boolean transformed;
    private float turn = START_TURN;
    private boolean turning;
    private boolean sent;
    private Component message;
    private boolean messageBad;
    private long messageUntil;
    private int left;
    private int top;

    public CharacterCreatorScreen() {
        this(false, CharacterAppearance.DEFAULT.withLook(Look.NEW_CHARACTER));
    }

    private CharacterCreatorScreen(boolean editing, CharacterAppearance start) {
        super(Component.translatable(KEY + (editing ? "edit_title" : "title")));
        this.editing = editing;
        this.choice = start;
        this.page = editing ? Page.HAIR : Page.RACE;
        if (editing) {
            race = ClientPlayerData.getRace();
        }
    }

    /** For a character that already exists. The race stays. */
    static CharacterCreatorScreen edit(CharacterAppearance current) {
        return new CharacterCreatorScreen(true, current);
    }

    /** Opens the creator with an imported character in it. The player still has to save it. */
    public static void openWith(CharacterCode code) {
        waiting = code;
    }

    @SubscribeEvent
    public static void openWhenReady(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            waiting = null;
        } else if (waiting != null && minecraft.screen == null) {
            var current = minecraft.player.getData(ModAttachments.CHARACTER_APPEARANCE);
            var screen = current.created() ? edit(current) : new CharacterCreatorScreen();
            screen.use(waiting);
            waiting = null;
            minecraft.setScreen(screen);
        }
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
        overlays.clear();
        swatches.clear();
        matchButton = null;
        sliders.clear();

        var pages = Arrays.stream(Page.values()).filter(value -> !editing || value != Page.RACE).toList();
        for (int i = 0; i < pages.size(); i++) {
            Page value = pages.get(i);
            int tabWidth = PAGE_WIDTH / pages.size();
            var tab = new ClassicButton(left + PAGE_X + i * tabWidth, top + 24, tabWidth - 2, 20, Component.empty(),
                    ClassicButton.Style.TAB, pressed -> open(value),
                    message -> narration(value.label(), page == value));
            tab.setTooltip(Tooltip.create(value.label()));
            tab.setSelected(page == value);
            addRenderableWidget(tab);
            icon(tab, value.icon, () -> page == value ? ClassicUi.GOLD : ClassicUi.TEXT);
        }

        switch (page) {
            case RACE -> buildRace();
            case HAIR -> buildHair();
            case FACE -> buildFace();
            case BODY -> buildBody();
            case CLOTHES -> buildClothes();
            case KI -> buildColor(68, "aura", AURA_COLORS, () -> choice.auraColor(), rgb -> choice = choice.withAura(rgb));
        }
        buildFooter();
    }

    private void open(Page value) {
        if (page != value) {
            page = value;
            trimColor = false;
            browColor = false;
            listPage = -1;
            refresh();
        }
    }

    /** Rebuilds the page and puts keyboard focus back where it was. */
    private void refresh() {
        int focused = children().indexOf(getFocused());
        rebuildWidgets();
        if (focused >= 0 && focused < children().size()) {
            setFocused(children().get(focused));
        }
    }

    private static net.minecraft.network.chat.MutableComponent narration(Component name, boolean selected) {
        return selected ? name.copy().append(", ").append(Component.translatable(KEY + "selected")) : name.copy();
    }

    /** One choice in a grid. What it shows is drawn as an overlay by the caller. */
    private ClassicButton cell(int x, int y, int width, int height, Component name, boolean selected, Runnable pick) {
        var button = new ClassicButton(left + PAGE_X + x, top + y, width, height, Component.empty(),
                ClassicButton.Style.CHOICE, pressed -> {
                    pick.run();
                    refresh();
                }, message -> narration(name, selected));
        button.setTooltip(Tooltip.create(name));
        button.setSelected(selected);
        return addRenderableWidget(button);
    }

    private void icon(ClassicButton button, PixelIcon icon, IntSupplier color) {
        overlays.add(g -> {
            g.pose().pushMatrix();
            g.pose().translate(button.getX() + button.getWidth() / 2 - 7, button.getY() + button.getHeight() / 2 - 7);
            g.pose().scale(14.0F / icon.size());
            icon.draw(g, 0, 0, color.getAsInt());
            g.pose().popMatrix();
        });
    }

    private void buildRace() {
        for (Race value : Race.values()) {
            var name = Component.translatable(KEY + "race." + value.name().toLowerCase(Locale.ROOT));
            var button = new ClassicButton(left + PAGE_X + value.ordinal() * 92, top + 64, 90, 22, name,
                    ClassicButton.Style.CHOICE, pressed -> {
                        race = value;
                        transformed &= race == Race.SAIYAN;
                        refresh();
                    }, message -> narration(name, race == value));
            button.setSelected(race == value);
            addRenderableWidget(button);
        }
    }

    /** The part of a list that fits, with arrows next to the heading if there is more. */
    private List<String> visible(List<String> all, String chosen, int perPage) {
        listPages = Math.max(1, (all.size() + perPage - 1) / perPage);
        if (listPage < 0) {
            listPage = Math.max(0, all.indexOf(chosen)) / perPage;
        }
        listPage = Math.min(listPage, listPages - 1);
        if (listPages > 1) {
            addPageButton(PAGER_X, "previous", "<", -1);
            addPageButton(PAGER_X + 38, "next", ">", 1);
            overlays.add(g -> ClassicUi.centered(g, font, Component.literal((listPage + 1) + "/" + listPages),
                    left + PAGE_X + PAGER_X + 25, top + PAGE_Y, 24, ClassicUi.TEXT));
        }
        return all.subList(listPage * perPage, Math.min(all.size(), (listPage + 1) * perPage));
    }

    private void addPageButton(int x, String key, String label, int step) {
        var name = Component.translatable(KEY + key);
        var button = new ClassicButton(left + PAGE_X + x, top + PAGE_Y - 3, 12, 12, Component.literal(label),
                ClassicButton.Style.NORMAL, pressed -> turnPage(step), message -> name.copy());
        button.setTooltip(Tooltip.create(name));
        addRenderableWidget(button);
    }

    private void turnPage(int step) {
        listPage = Math.floorMod(listPage + step, listPages);
        refresh();
    }

    /** The wheel over the page also turns a long list. */
    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        boolean list = page == Page.HAIR || page == Page.CLOTHES;
        if (list && listPages > 1 && scrollY != 0
                && ClassicUi.contains(x, y, left + PAGE_X, top + PAGE_Y, PAGE_WIDTH, 76)) {
            turnPage(scrollY > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    private void buildHair() {
        var styles = visible(CharacterParts.hairStyles(), choice.hairStyle(), HAIR_PER_PAGE);
        for (int i = 0; i < styles.size(); i++) {
            String style = styles.get(i);
            var button = cell(i % 6 * 30 + 1, 62 + i / 6 * 32, 29, 30, name("hair", style),
                    style.equals(choice.hairStyle()), () -> choice = choice.withHair(style, choice.hairColor()));
            overlays.add(g -> hairPicture(g, style, button.getX() + 2, button.getY() + 2));
        }
        buildColor(130, "hair_color", HAIR_COLORS, () -> choice.hairColor(),
                rgb -> choice = choice.withHair(choice.hairStyle(), rgb));
    }

    private void hairPicture(GuiGraphicsExtractor g, String style, int x, int y) {
        // A pale backdrop, or dark hair would sink into the button.
        g.fill(x + 1, y, x + 24, y + 26, 0xFF7E9ACB);
        int skin = 0xFF000000 | choice.look().skin();
        picture(g, "head", x, y, skin);
        var file = pictureFile(style);
        if (!CharacterParts.isHair(style) || minecraft.getResourceManager().getResource(file).isEmpty()
                && !CharacterParts.BALD.equals(style)) {
            // An addon without the picture still gets a usable button.
            ClassicUi.centered(g, font, Component.literal("?"), x + 12, y + 8, 20, ClassicUi.TEXT);
            return;
        }
        if (!CharacterParts.BALD.equals(style)) {
            // Lifted, so black hair still shows its shape at this size.
            picture(g, style, x, y, 0xFF000000 | lift(choice.hairColor()));
        }
    }

    private static int lift(int rgb) {
        int out = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int channel = rgb >> shift & 255;
            out |= Math.min(255, 18 + channel + channel / 6) << shift;
        }
        return out;
    }

    private static Identifier pictureFile(String style) {
        return CharacterParts.id(style).withPath(path -> "textures/gui/creator/hair/" + path + ".png");
    }

    private static void picture(GuiGraphicsExtractor g, String name, int x, int y, int color) {
        g.blit(RenderPipelines.GUI_TEXTURED, pictureFile(name), x, y, 0, 0, 25, 25, 48, 48, 48, 48, color);
    }

    private void buildFace() {
        for (int i = 0; i < Look.EYES.size(); i++) {
            String eyes = Look.EYES.get(i);
            var button = cell(i * 30 + 1, 62, 29, 20, name("eyes", eyes),
                    eyes.equals(choice.look().eyes()),
                    () -> choice = choice.withLook(choice.look().withEyes(eyes)));
            overlays.add(g -> facePicture(g, choice.withLook(choice.look().withEyes(eyes)), button, 5));
        }
        for (int i = 0; i < Look.MOUTHS.size(); i++) {
            String mouth = Look.MOUTHS.get(i);
            var button = cell(i * 30 + 1, 98, 29, 20, name("mouth", mouth),
                    mouth.equals(choice.look().mouth()),
                    () -> choice = choice.withLook(choice.look().withMouth(mouth)));
            overlays.add(g -> facePicture(g, choice.withLook(choice.look().withMouth(mouth)), button, 9));
        }
        for (int i = 0; i < 2; i++) {
            boolean brows = i == 1;
            var name = Component.translatable(KEY + (brows ? "brow_color" : "eye_color"));
            var button = new ClassicButton(left + PAGE_X + i * 53, top + 126, 52, 14,
                    Component.translatable(KEY + (brows ? "brows" : "eyes")), ClassicButton.Style.CHOICE, pressed -> {
                        browColor = brows;
                        refresh();
                    }, message -> narration(name, browColor == brows));
            button.setTooltip(Tooltip.create(name));
            button.setSelected(browColor == brows);
            addRenderableWidget(button);
        }
        if (browColor) {
            buildBrowColor();
        } else {
            buildColor(130, null, EYE_COLORS, () -> choice.look().eyeColor(),
                    rgb -> choice = choice.withLook(choice.look().withEyeColor(rgb)));
        }
    }

    private void buildBrowColor() {
        var name = Component.translatable(KEY + "match_hair");
        matchButton = new ClassicButton(left + PAGE_X, top + 142, 18, 16, Component.empty(), ClassicButton.Style.CHOICE,
                pressed -> {
                    choice = choice.withLook(choice.look().withBrowColor(Look.MATCH_HAIR));
                    refresh();
                }, message -> narration(name, matchesHair()));
        matchButton.setTooltip(Tooltip.create(name));
        matchButton.setSelected(matchesHair());
        addRenderableWidget(matchButton);
        icon(matchButton, PixelIcon.HAIR, () -> matchesHair() ? ClassicUi.GOLD : ClassicUi.TEXT);
        buildColor(130, null, HAIR_COLORS, () -> matchesHair() ? choice.hairColor() : choice.look().browColor(),
                rgb -> choice = choice.withLook(choice.look().withBrowColor(rgb)));
    }

    private boolean matchesHair() {
        return choice.look().browColor() == Look.MATCH_HAIR;
    }

    /** Part of the face at double size, from the given row of the picture down. */
    private void facePicture(GuiGraphicsExtractor g, CharacterAppearance shown, ClassicButton button, int row) {
        var texture = PlayerLooks.texture(new PlayerLooks.Shown(shown, null), slim());
        g.blit(RenderPipelines.GUI_TEXTURED, texture, button.getX() + 3, button.getY() + 3, 18, 16 + row, 23, 13,
                12, 7, LookTextures.SIZE, LookTextures.SIZE);
    }

    private void buildBody() {
        buildColor(50, "skin", SKIN_TONES, () -> choice.look().skin(),
                rgb -> choice = choice.withLook(choice.look().withSkin(rgb)));
        addBodySlider(143, "height", share(body().height(), Body.SHORTEST, Body.TALLEST), value ->
                body().withHeight((int) Math.round(Mth.lerp(value, Body.SHORTEST, Body.TALLEST))),
                () -> share(body().height(), Body.SHORTEST, Body.TALLEST));
        addBodySlider(177, "build", share(body().build(), Body.SLIMMEST, Body.STRONGEST), value -> {
            int build = (int) Math.round(Mth.lerp(value, Body.SLIMMEST, Body.STRONGEST));
            // Easy to get back to average.
            return body().withBuild(Math.abs(build) < 6 ? 0 : build);
        }, () -> share(body().build(), Body.SLIMMEST, Body.STRONGEST));
    }

    private Body body() {
        return choice.look().body();
    }

    private static double share(int value, int from, int to) {
        return (value - from) / (double) (to - from);
    }

    private void addBodySlider(int y, String name, double value, DoubleFunction<Body> read, DoubleSupplier shown) {
        addRenderableWidget(new ClassicSlider(left + PAGE_X, top + y, PAGE_WIDTH, 12, Component.translatable(KEY + name),
                value, at -> at <= shown.getAsDouble() ? 0x4E86D8 : 0x26324E,
                moved -> choice = choice.withLook(choice.look().withBody(read.apply(moved)))));
    }

    private String buildName() {
        int build = body().build();
        return build < -60 ? "slim" : build < -5 ? "lean" : build <= 5 ? "average" : build < 40 ? "athletic"
                : build < 80 ? "muscular" : "powerful";
    }

    private void buildClothes() {
        var outfits = visible(CharacterParts.outfits(), choice.look().outfit(), OUTFITS_PER_PAGE);
        for (int i = 0; i < outfits.size(); i++) {
            String outfit = outfits.get(i);
            var button = cell(i * 61 + 1, 60, 59, 45, name("outfit", outfit),
                    outfit.equals(choice.look().outfit()),
                    () -> choice = choice.withLook(choice.look().withOutfit(outfit)));
            overlays.add(g -> outfitPicture(g, outfit, button.getX() + 14, button.getY() + 2));
        }
        for (int i = 0; i < 2; i++) {
            boolean trim = i == 1;
            var name = Component.translatable(KEY + (trim ? "trim_color" : "main_color"));
            var button = new ClassicButton(left + PAGE_X + i * 92, top + 108, 90, 15, name, ClassicButton.Style.CHOICE,
                    pressed -> {
                        trimColor = trim;
                        refresh();
                    }, message -> narration(name, trimColor == trim));
            button.setSelected(trimColor == trim);
            addRenderableWidget(button);
        }
        buildColor(128, trimColor ? "trim_color" : "main_color", CLOTH_COLORS,
                () -> trimColor ? choice.look().trimColor() : choice.look().mainColor(),
                rgb -> choice = choice.withLook(choice.look().withOutfitColors(
                        trimColor ? choice.look().mainColor() : rgb, trimColor ? rgb : choice.look().trimColor())));
    }

    /** The outfit from the front, without the head: both arms, the body and the legs with their outer layers. */
    private void outfitPicture(GuiGraphicsExtractor g, String outfit, int x, int y) {
        // Always the wide arms, as a small picture reads better with them.
        var texture = PlayerLooks.texture(new PlayerLooks.Shown(
                choice.withLook(choice.look().withOutfit(outfit)), null), false);
        int[][] parts = {{40, 40, 8, 24, 8, 0}, {40, 72, 8, 24, 8, 0}, {88, 40, 8, 24, 0, 0}, {88, 72, 8, 24, 0, 0},
                {72, 104, 8, 24, 24, 0}, {104, 104, 8, 24, 24, 0}, {8, 40, 8, 24, 8, 24}, {8, 72, 8, 24, 8, 24},
                {40, 104, 8, 24, 16, 24}, {8, 104, 8, 24, 16, 24}};
        for (int[] part : parts) {
            int wide = part[0] == 40 && part[1] < 100 ? 16 : part[2];
            g.blit(RenderPipelines.GUI_TEXTURED, texture, x + part[4], y + part[5] * 42 / 48, part[0], part[1], wide, 21,
                    wide, part[3], LookTextures.SIZE, LookTextures.SIZE);
        }
    }

    /** Every colour can be set three ways: a swatch, a hex code or the sliders. They all show the same colour. */
    private void buildColor(int y, @Nullable String label, int[] presets, IntSupplier current, IntConsumer set) {
        int start = y + 12;
        // One more button shares the row with the swatches for the eyebrows.
        int pitch = matchButton == null ? SWATCH_PITCH : PAGE_WIDTH / (presets.length + 1);
        int from = matchButton == null ? 0 : pitch;
        boolean matches = matchButton != null && matchesHair();
        for (int i = 0; i < presets.length; i++) {
            int rgb = presets[i];
            var name = Component.translatable(KEY + "swatch", i + 1);
            var swatch = new ClassicButton(left + PAGE_X + from + i * pitch, top + start, pitch - 2, 16, Component.empty(),
                    ClassicButton.Style.CHOICE, pressed -> {
                        set.accept(rgb);
                        refresh();
                    }, message -> narration(name, !matches && current.getAsInt() == rgb));
            swatch.setSelected(!matches && current.getAsInt() == rgb);
            swatches.add(addRenderableWidget(swatch));
            overlays.add(g -> drawSwatch(g, swatch, rgb));
        }
        readSliders(current.getAsInt());

        int right = left + PAGE_X + PAGE_WIDTH;
        hexBox = new EditBox(font, right - 72, top + y, 44, 10, Component.translatable(KEY + "hex"));
        hexBox.setBordered(false);
        hexBox.setMaxLength(7);
        hexBox.setTextColor(ClassicUi.TEXT);
        hexBox.setValue(hex(current.getAsInt()));
        hexBox.setTooltip(Tooltip.create(Component.translatable(KEY + "hex_tooltip")));
        hexBox.setResponder(text -> {
            int typed = parseHex(text);
            hexBox.setTextColor(typed < 0 ? ClassicUi.WARNING : ClassicUi.TEXT);
            if (typed >= 0 && typed != current.getAsInt()) {
                set.accept(typed);
                readSliders(typed);
                for (int i = 0; i < sliders.size(); i++) {
                    sliders.get(i).show(hsb[i]);
                }
                showSwatches(presets, typed);
            }
        });
        addRenderableWidget(hexBox);
        addHexButton(right - 26, y, "copy", PixelIcon.COPY,
                () -> minecraft.keyboardHandler.setClipboard(hex(current.getAsInt())));
        addHexButton(right - 12, y, "paste", PixelIcon.PASTE, () -> {
            int pasted = parseHex(minecraft.keyboardHandler.getClipboard().strip());
            if (pasted >= 0) {
                hexBox.setValue(hex(pasted));
            }
        });

        Runnable changed = () -> {
            int rgb = Color.HSBtoRGB(hsb[0], hsb[1], hsb[2]) & 0xFFFFFF;
            set.accept(rgb);
            hexBox.setValue(hex(rgb));
            showSwatches(presets, rgb);
        };
        addSlider(0, start + 21, "hue", at -> Color.HSBtoRGB((float) at, 0.8F, 1), changed);
        addSlider(1, start + 34, "saturation", at -> Color.HSBtoRGB(hsb[0], (float) at, Math.max(0.35F, hsb[2])), changed);
        addSlider(2, start + 47, "brightness", at -> Color.HSBtoRGB(hsb[0], hsb[1], (float) at), changed);
        if (label != null) {
            overlays.add(g -> g.text(font, Component.translatable(KEY + label), left + PAGE_X, top + y, ClassicUi.MUTED));
        }
    }

    private void addHexButton(int x, int y, String key, PixelIcon icon, Runnable action) {
        var name = Component.translatable(KEY + key);
        var button = new ClassicButton(x, top + y - 3, 13, 13, Component.empty(), ClassicButton.Style.NORMAL,
                pressed -> action.run(), message -> name.copy());
        button.setTooltip(Tooltip.create(name));
        addRenderableWidget(button);
        overlays.add(g -> icon.draw(g, x + 3, top + y, ClassicUi.TEXT));
    }

    /** Keeps the hue of a grey or black, which has none of its own. */
    private void readSliders(int rgb) {
        if ((Color.HSBtoRGB(hsb[0], hsb[1], hsb[2]) & 0xFFFFFF) != rgb) {
            Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, hsb);
        }
    }

    private void showSwatches(int[] presets, int rgb) {
        if (matchButton != null) {
            matchButton.setSelected(false);
        }
        for (int i = 0; i < presets.length; i++) {
            swatches.get(i).setSelected(rgb == presets[i]);
        }
    }

    private static String hex(int rgb) {
        return String.format(Locale.ROOT, "#%06X", rgb);
    }

    /** The colour in "#FF8800" or "ff8800", or -1. */
    private static int parseHex(String text) {
        String digits = text.startsWith("#") ? text.substring(1) : text;
        return digits.matches("[0-9a-fA-F]{6}") ? Integer.parseInt(digits, 16) : -1;
    }

    private void addSlider(int channel, int y, String name, DoubleToIntFunction track, Runnable changed) {
        sliders.add(addRenderableWidget(new ClassicSlider(left + PAGE_X, top + y, PAGE_WIDTH, 10,
                Component.translatable("screen.dragonblocksuper.move_editor." + name), hsb[channel], track, value -> {
                    hsb[channel] = (float) value;
                    changed.run();
                })));
    }

    private void buildFooter() {
        String[] names = {"turn", "random", "export", "import", "transform"};
        PixelIcon[] icons = {PixelIcon.TURN, PixelIcon.DICE, PixelIcon.EXPORT, PixelIcon.IMPORT, PixelIcon.FLAME};
        int count = race == Race.SAIYAN ? names.length : names.length - 1;
        int each = (VIEW_WIDTH + 1) / count;
        for (int i = 0; i < count; i++) {
            int index = i;
            var name = Component.translatable(KEY + names[i]);
            var button = new ClassicButton(left + VIEW_X + i * each, top + BUTTONS_Y, each - 1, 20, Component.empty(),
                    ClassicButton.Style.CHOICE, pressed -> {
                        switch (index) {
                            case 0 -> turn += 90;
                            case 1 -> randomize();
                            case 2 -> exportCode();
                            case 3 -> importCode();
                            default -> transformed = !transformed;
                        }
                        refresh();
                    }, message -> narration(name, index == 4 && transformed));
            button.setTooltip(Tooltip.create(name));
            button.setSelected(index == 4 && transformed);
            addRenderableWidget(button);
            icon(button, icons[i], () -> index == 4 && transformed ? ClassicUi.GOLD : ClassicUi.TEXT);
        }
        int main = editing ? 104 : PAGE_WIDTH;
        if (editing) {
            addRenderableWidget(new ClassicButton(left + PAGE_X, top + BUTTONS_Y, PAGE_WIDTH - main - 4, 20,
                    Component.translatable("gui.cancel"), ClassicButton.Style.NORMAL, pressed -> onClose()));
        }
        addRenderableWidget(new ClassicButton(left + PAGE_X + PAGE_WIDTH - main, top + BUTTONS_Y, main, 20,
                Component.translatable(KEY + (editing ? "save" : "confirm")), ClassicButton.Style.PRIMARY, pressed -> {
                    ClientPacketDistributor.sendToServer(new CreateCharacterPayload(race.ordinal(), choice));
                    sent = true;
                    if (editing) {
                        onClose();
                    }
                }));
    }

    private void exportCode() {
        minecraft.keyboardHandler.setClipboard(new CharacterCode(race, choice).write());
        say("exported", false);
    }

    private void importCode() {
        CharacterCode.read(minecraft.keyboardHandler.getClipboard())
                .ifPresentOrElse(this::use, () -> say("import_failed", true));
    }

    /** An existing character keeps its race, as that is more than looks. */
    private void use(CharacterCode code) {
        choice = code.appearance();
        listPage = -1;
        if (!editing) {
            race = code.race();
        }
        transformed &= race == Race.SAIYAN;
        say(race == code.race() ? "imported" : "imported_look", false);
    }

    private void say(String key, boolean bad) {
        message = Component.translatable(KEY + key);
        messageBad = bad;
        messageUntil = Util.getMillis() + MESSAGE_MILLIS;
    }

    private void drawMessage(GuiGraphicsExtractor g) {
        if (message == null || Util.getMillis() > messageUntil) {
            return;
        }
        var lines = font.split(message, VIEW_WIDTH - 12);
        int y = top + VIEW_Y + 2;
        g.fill(left + VIEW_X + 2, y, left + VIEW_X + VIEW_WIDTH - 2, y + lines.size() * 10 + 5, ClassicUi.OUTLINE);
        for (int i = 0; i < lines.size(); i++) {
            g.text(font, lines.get(i), left + VIEW_X + 6, y + 3 + i * 10, messageBad ? ClassicUi.WARNING : ClassicUi.TEXT);
        }
    }

    /** A new character out of the ready-made parts. The race stays, as it is more than looks. */
    private void randomize() {
        var random = new Random();
        listPage = -1;
        int main = pick(random, CLOTH_COLORS);
        int trim = pick(random, CLOTH_COLORS);
        while (trim == main) {
            trim = pick(random, CLOTH_COLORS);
        }
        // Mostly human skin tones. The last two are for fun.
        int skin = SKIN_TONES[random.nextInt(random.nextInt(5) == 0 ? SKIN_TONES.length : SKIN_TONES.length - 2)];
        var look = new Look(skin, pick(random, Look.EYES), pick(random, EYE_COLORS), pick(random, Look.MOUTHS),
                pick(random, CharacterParts.outfits()), main, trim)
                .withBody(new Body(90 + random.nextInt(19), random.nextInt(161) - 60));
        choice = choice.withHair(pick(random, CharacterParts.hairStyles()), pick(random, HAIR_COLORS))
                .withAura(pick(random, AURA_COLORS)).withLook(look);
    }

    private static int pick(Random random, int[] from) {
        return from[random.nextInt(from.length)];
    }

    private static String pick(Random random, List<String> from) {
        return from.get(random.nextInt(from.size()));
    }

    private static Component name(String group, String value) {
        if (!value.contains(":")) {
            return Component.translatable(KEY + group + "." + value);
        }
        // Addons use a key of their own, such as "hair.myaddon.afro".
        return CharacterParts.isHair(value) || CharacterParts.isOutfit(value)
                ? Component.translatable(CharacterParts.id(value).toLanguageKey(group))
                : Component.translatable(KEY + "missing");
    }

    private boolean slim() {
        return minecraft.player != null && minecraft.player.getSkin().model()
                == net.minecraft.world.entity.player.PlayerModelType.SLIM;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        g.fill(0, 0, width, height, ClassicUi.DIM);
        ClassicUi.panel(g, left, top, PANEL_WIDTH, PANEL_HEIGHT);
        ClassicUi.header(g, left, top, PANEL_WIDTH);
        ClassicUi.inset(g, left + VIEW_X, top + VIEW_Y, VIEW_WIDTH, VIEW_HEIGHT);
        g.fill(left + PAGE_X, top + 44, left + PAGE_X + PAGE_WIDTH - 2, top + 45, ClassicUi.FRAME_LIGHT);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        ClassicUi.centered(g, font, title, left + PANEL_WIDTH / 2, top + 7, PANEL_WIDTH - 16, ClassicUi.TEXT);
        drawPreview(g);
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        overlays.forEach(overlay -> overlay.draw(g));
        drawMessage(g);

        int x = left + PAGE_X;
        int right = x + PAGE_WIDTH;
        switch (page) {
            case RACE -> {
                g.text(font, page.label(), x, top + PAGE_Y, ClassicUi.MUTED);
                paragraph(g, race == Race.SAIYAN ? "saiyan_note" : "human_note", 94);
                paragraph(g, "start_note", 134);
            }
            case HAIR -> heading(g, "hair", choice.hairStyle(), PAGE_Y, right);
            case FACE -> {
                heading(g, "eyes", choice.look().eyes(), PAGE_Y, right);
                heading(g, "mouth", choice.look().mouth(), 87, right);
            }
            case BODY -> {
                g.text(font, Component.translatable(KEY + "height"), x, top + 131, ClassicUi.MUTED);
                ClassicUi.right(g, font, Component.translatable(KEY + "height.value", body().centimetres()), right,
                        top + 131, ClassicUi.TEXT);
                g.text(font, Component.translatable(KEY + "build"), x, top + 165, ClassicUi.MUTED);
                ClassicUi.right(g, font, Component.translatable(KEY + "build." + buildName()), right, top + 165,
                        ClassicUi.TEXT);
            }
            case CLOTHES -> heading(g, "outfit", choice.look().outfit(), PAGE_Y, right);
            case KI -> {
                g.text(font, page.label(), x, top + PAGE_Y, ClassicUi.MUTED);
                paragraph(g, "aura_note", 146);
            }
        }
    }

    /** The group's name on the left and the choice on the right. */
    private void heading(GuiGraphicsExtractor g, String group, String value, int y, int right) {
        g.text(font, Component.translatable(KEY + group), left + PAGE_X, top + y, ClassicUi.MUTED);
        var chosen = name(group, value);
        boolean paged = y == PAGE_Y && page != Page.FACE && listPages > 1;
        String text = font.plainSubstrByWidth(chosen.getString(), PAGE_WIDTH - (paged ? PAGER_X + 54 : 40));
        ClassicUi.right(g, font, Component.literal(text), right, top + y, ClassicUi.TEXT);
    }

    private void paragraph(GuiGraphicsExtractor g, String key, int y) {
        var lines = font.split(Component.translatable(KEY + key), PAGE_WIDTH);
        for (int i = 0; i < lines.size(); i++) {
            g.text(font, lines.get(i), left + PAGE_X, top + y + i * 10, ClassicUi.CYAN);
        }
    }

    private static void drawSwatch(GuiGraphicsExtractor g, ClassicButton button, int rgb) {
        int x = button.getX();
        int y = button.getY();
        g.fill(x + 3, y + 3, x + button.getWidth() - 3, y + button.getHeight() - 3, 0xFF000000 | rgb);
        if (button.isSelected()) {
            // A check mark as well as the gold ring, so the choice does not rely on colour.
            PixelIcon.CHECK.draw(g, x + button.getWidth() / 2 - 2, y + 5, ClassicUi.OUTLINE);
            PixelIcon.CHECK.draw(g, x + button.getWidth() / 2 - 3, y + 4, ClassicUi.TEXT);
        }
    }

    private void drawPreview(GuiGraphicsExtractor g) {
        var form = transformed ? PlayerForms.SUPER_SAIYAN : null;
        int aura = form != null ? form.auraColor() : choice.auraColor();
        int x0 = left + VIEW_X + 1;
        int y0 = top + VIEW_Y + 1;
        int x1 = left + VIEW_X + VIEW_WIDTH - 1;
        int y1 = top + VIEW_Y + VIEW_HEIGHT - 1;
        int centre = (x0 + x1) / 2;
        g.fill(centre - 32, y1 - 13, centre + 32, y1 - 10, ClassicUi.shade(aura, 1.0F));
        g.fill(centre - 24, y1 - 10, centre + 24, y1 - 8, ClassicUi.shade(aura, 0.55F));
        AuraPainter.preview(g, aura, centre, y1 - 13, 46.0F, x0, y0, x1, y1);
        if (minecraft.player == null
                || !(minecraft.getEntityRenderDispatcher().extractEntity(minecraft.player, 1.0F) instanceof AvatarRenderState state)) {
            return;
        }
        state.shadowPieces.clear();
        state.outlineColor = 0;
        state.nameTag = null;
        state.bodyRot = 180.0F;
        state.yRot = 0.0F;
        state.xRot = -6.0F;
        state.scale = body().scale();
        state.capeLean = 0;
        state.skin = minecraft.player.getSkin();
        PlayerLooks.show(state, new PlayerLooks.Shown(choice, form));
        var tilt = new Quaternionf().rotateX((float) Math.toRadians(8));
        var rotation = new Quaternionf().rotateZ((float) Math.PI).mul(tilt)
                .rotateY((float) Math.toRadians(turn));
        // Sized and placed so the tallest hair stays inside the box. The last value moves the figure down.
        g.entity(state, 56.0F, new Vector3f(0.0F, 1.12F, 0.0F), rotation, null, x0, y0, x1, y1);
    }

    private boolean overPreview(double x, double y) {
        return ClassicUi.contains(x, y, left + VIEW_X, top + VIEW_Y, VIEW_WIDTH, VIEW_HEIGHT);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        turning = overPreview(event.x(), event.y());
        return turning || super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (turning) {
            turn += (float) dragX * 1.6F;
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        turning = false;
        return super.mouseReleased(event);
    }

    @Override
    public void tick() {
        // Created on the server, or already made in another way.
        if (minecraft.player == null
                || !editing && minecraft.player.getData(ModAttachments.CHARACTER_APPEARANCE).created()) {
            minecraft.setScreen(null);
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(editing && !sent ? new CharacterScreen() : null);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return editing;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
