package com.alex2k.dragonblocksuper.client.screen;

import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.client.data.ClientPlayerData;
import com.alex2k.dragonblocksuper.client.gui.ClassicButton;
import com.alex2k.dragonblocksuper.client.gui.ClassicSlider;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.client.gui.PixelIcon;
import com.alex2k.dragonblocksuper.client.ki.KiPreview;
import com.alex2k.dragonblocksuper.move.KiAttacks;
import com.alex2k.dragonblocksuper.move.Move;
import com.alex2k.dragonblocksuper.move.MoveCasting;
import com.alex2k.dragonblocksuper.move.MoveCode;
import com.alex2k.dragonblocksuper.move.MoveStats;
import com.alex2k.dragonblocksuper.move.MoveStyle;
import com.alex2k.dragonblocksuper.move.MoveTrim;
import com.alex2k.dragonblocksuper.move.Moves;
import com.alex2k.dragonblocksuper.move.PlayerMove;
import com.alex2k.dragonblocksuper.move.PlayerMove.Upgrade;
import com.alex2k.dragonblocksuper.network.MoveActionPayload;
import com.alex2k.dragonblocksuper.network.SaveMovePayload;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Makes a new version of a learned move, or changes one: its name, colours and levels, with the move performed live. */
public class MoveEditorScreen extends Screen {
    private static final String KEY = "screen.dragonblocksuper.move.";
    private static final int PANEL_WIDTH = 312;
    private static final int PANEL_HEIGHT = 224;
    private static final int PREVIEW_Y = 21;
    private static final int PREVIEW_HEIGHT = 86;
    private static final int LEFT_WIDTH = 146;
    private static final int RIGHT_X = 158;
    private static final int RIGHT_WIDTH = 148;
    private static final int CHOICE_X = 38;
    private static final int LEVEL_Y = 110;
    private static final int LEVEL_PITCH = 23;
    private static final int[] SWATCHES = {0x4DA6FF, 0x42E8E0, 0x65E978, 0xC8F04A, 0xFFE14A, 0xFFA62E,
            0xFF535C, 0xFF6FB5, 0xBF79FF, 0x6A5CFF, 0xFFFFFF, 0x2B2F45};

    private enum Page { FLAMES, CORE, STYLE }

    private final List<Move> kinds = new ArrayList<>();
    private final EnumMap<Upgrade, ClassicButton> levelButtons = new EnumMap<>(Upgrade.class);
    private final List<ClassicButton> swatches = new ArrayList<>();
    private final List<ClassicSlider> sliders = new ArrayList<>();
    private final float[] hsb = new float[3];

    /** The saved move being changed, or null while making a new one. */
    private PlayerMove saved;
    private int kind;
    private String name = "";
    private int color = PlayerMove.AURA_COLOR;
    private int core = PlayerMove.WHITE;
    private MoveTrim trim = MoveTrim.CLASSIC;
    private Page page = Page.FLAMES;
    private Component message;
    private int messageUntil;
    /** After asking for a new move, the first key that answer can have. */
    private int awaitedKey = -1;
    private boolean confirmDelete;
    private int ticks;
    private int left;
    private int top;
    private EditBox nameBox;
    private ClassicButton saveButton;

    public MoveEditorScreen(PlayerMove saved) {
        super(Component.translatable(KEY + (saved == null ? "create" : "edit")));
        this.saved = saved;
        if (saved != null) {
            name = saved.name();
            color = saved.color();
            core = saved.core();
            trim = saved.trim();
        }
    }

    @Override
    protected void init() {
        left = (width - PANEL_WIDTH) / 2;
        top = (height - PANEL_HEIGHT) / 2;
        kinds.clear();
        levelButtons.clear();
        swatches.clear();
        sliders.clear();
        if (minecraft.player == null) {
            return;
        }
        for (Move move : Moves.all()) {
            if (saved != null ? move.id().equals(saved.move()) : Abilities.hasLearned(minecraft.player, move.id())) {
                kinds.add(move);
            }
        }
        if (kinds.isEmpty()) {
            return;
        }
        kind = Math.clamp(kind, 0, kinds.size() - 1);
        int x = left + 6;

        nameBox = new EditBox(font, x + 4, top + LEVEL_Y + 4, LEFT_WIDTH - 38, 10, nameBox,
                Component.translatable(KEY + "name"));
        nameBox.setBordered(false);
        nameBox.setMaxLength(PlayerMove.MAX_NAME);
        nameBox.setValue(name);
        nameBox.setTextColor(ClassicUi.TEXT);
        nameBox.setHint(Component.translatable(kinds.get(kind).translationKey()));
        nameBox.setResponder(value -> name = value);
        addRenderableWidget(nameBox);
        addCodeButton(x + LEFT_WIDTH - 31, "copy_code", PixelIcon.EXPORT, this::copyCode);
        addCodeButton(x + LEFT_WIDTH - 15, "paste_code", PixelIcon.IMPORT, this::pasteCode);

        int kindY = top + 127;
        if (saved == null && kinds.size() > 1) {
            addRenderableWidget(new ClassicButton(x, kindY, 14, 14, Component.literal("<"), ClassicButton.Style.NORMAL,
                    pressed -> chooseKind(-1), ignored -> Component.translatable(KEY + "previous_kind")));
            addRenderableWidget(new ClassicButton(x + LEFT_WIDTH - 14, kindY, 14, 14, Component.literal(">"),
                    ClassicButton.Style.NORMAL, pressed -> chooseKind(1),
                    ignored -> Component.translatable(KEY + "next_kind")));
        }

        int partY = top + 145;
        for (Page tab : Page.values()) {
            var button = new ClassicButton(x + tab.ordinal() * 49, partY, 48, 14,
                    Component.translatable(KEY + tab.name().toLowerCase(Locale.ROOT)), ClassicButton.Style.CHOICE,
                    pressed -> {
                        page = tab;
                        rebuildWidgets();
                    });
            button.setSelected(page == tab);
            addRenderableWidget(button);
        }
        if (page == Page.STYLE) {
            addChoice(0, "shape", trim.form().key(), step -> trim = trim.with(turn(MoveTrim.Form.values(), trim.form(), step)));
            addChoice(1, "trail", trim.trail().key(), step -> trim = trim.with(turn(MoveTrim.Trail.values(), trim.trail(), step)));
            addChoice(2, "sound", trim.voice().key(), step -> {
                trim = trim.with(turn(MoveTrim.Voice.values(), trim.voice(), step));
                listen();
            });
        } else {
            buildColors(x);
        }

        x = left + RIGHT_X;
        for (Upgrade upgrade : Upgrade.values()) {
            var button = new ClassicButton(x + RIGHT_WIDTH - 21, top + LEVEL_Y + upgrade.ordinal() * LEVEL_PITCH + 1,
                    20, 19, Component.literal("+"), ClassicButton.Style.NORMAL, pressed -> {
                        if (saved != null) {
                            ClientPacketDistributor.sendToServer(new MoveActionPayload(
                                    MoveActionPayload.Action.UPGRADE, saved.key(), upgrade.ordinal()));
                        }
                    }, ignored -> levelMessage(upgrade).copy());
            levelButtons.put(upgrade, addRenderableWidget(button));
        }
        int buttonY = top + 182;
        if (saved != null) {
            addRenderableWidget(new ClassicButton(x, buttonY, RIGHT_WIDTH, 15,
                    confirmDelete ? Component.translatable(KEY + "delete_sure", saved.invested())
                            : Component.translatable(KEY + "delete"), ClassicButton.Style.NORMAL, pressed -> {
                        if (confirmDelete) {
                            ClientPacketDistributor.sendToServer(new MoveActionPayload(
                                    MoveActionPayload.Action.DELETE, saved.key(), 0));
                            onClose();
                        } else {
                            confirmDelete = true;
                            rebuildWidgets();
                        }
                    }));
        }
        addRenderableWidget(new ClassicButton(x, top + 200, 46, 18, Component.translatable("gui.back"),
                ClassicButton.Style.NORMAL, pressed -> onClose()));
        saveButton = addRenderableWidget(new ClassicButton(x + 50, top + 200, RIGHT_WIDTH - 50, 18,
                Component.translatable(KEY + (saved == null ? "create_button" : "save")), ClassicButton.Style.PRIMARY,
                pressed -> save()));
        refresh();
    }

    private void buildColors(int x) {
        boolean editingCore = page == Page.CORE;
        if (!editingCore) {
            // Following the aura means following the form too, so a Super Saiyan fires gold.
            var aura = new ClassicButton(x, top + 163, 11, 12, Component.empty(), ClassicButton.Style.CHOICE, pressed -> {
                setColor(color == PlayerMove.AURA_COLOR ? shownColor() : PlayerMove.AURA_COLOR);
                rebuildWidgets();
            }, ignored -> Component.translatable(KEY + "match_aura"));
            aura.setSelected(color == PlayerMove.AURA_COLOR);
            aura.setTooltip(Tooltip.create(Component.translatable(KEY + "match_aura_tooltip")));
            addRenderableWidget(aura);
        }
        for (int i = 0; i < SWATCHES.length; i++) {
            int rgb = SWATCHES[i];
            var swatch = new ClassicButton(x + (i + 1) * 146 / 13, top + 163, 11, 12, Component.empty(),
                    ClassicButton.Style.CHOICE, pressed -> {
                        setColor(rgb);
                        rebuildWidgets();
                    }, ignored -> Component.translatable(KEY + "swatch",
                            String.format(Locale.ROOT, "#%06X", rgb)));
            swatch.setSelected((page == Page.CORE ? core : color) == rgb);
            swatches.add(addRenderableWidget(swatch));
        }
        readHsb();
        addSlider(0, "hue", at -> Color.HSBtoRGB((float) at, 0.8F, 1));
        addSlider(1, "saturation", at -> Color.HSBtoRGB(hsb[0], (float) at, hsb[2]));
        addSlider(2, "brightness", at -> Color.HSBtoRGB(hsb[0], hsb[1], (float) at));
    }

    private void addCodeButton(int x, String id, PixelIcon icon, Runnable action) {
        var name = Component.translatable(KEY + id);
        var button = new ClassicButton(x, top + LEVEL_Y, 15, 15, Component.empty(), ClassicButton.Style.NORMAL,
                pressed -> action.run(), ignored -> name.copy()) {
            @Override
            protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
                super.extractContents(g, mouseX, mouseY, partialTick);
                icon.draw(g, getX() + 4, getY() + 3, ClassicUi.TEXT);
            }
        };
        button.setTooltip(Tooltip.create(name));
        addRenderableWidget(button);
    }

    /** A row with a name, the choice and a button on either side of it. */
    private void addChoice(int row, String id, String choice, IntConsumer turn) {
        int x = left + 6 + CHOICE_X;
        int y = top + 163 + row * 18;
        var name = Component.translatable(KEY + id);
        for (int step = -1; step <= 1; step += 2) {
            int by = step;
            addRenderableWidget(new ClassicButton(step < 0 ? x : left + 6 + LEFT_WIDTH - 14, y, 14, 14,
                    Component.literal(step < 0 ? "<" : ">"), ClassicButton.Style.NORMAL, pressed -> {
                        turn.accept(by);
                        ticks = 0;
                        rebuildWidgets();
                    }, ignored -> Component.translatable(KEY + (by < 0 ? "previous" : "next"), name,
                            Component.translatable(KEY + id + "." + choice))));
        }
    }

    private static <T> T turn(T[] all, T now, int step) {
        return all[Math.floorMod(Arrays.asList(all).indexOf(now) + step, all.length)];
    }

    /** Lets the player hear a sound they picked. */
    private void listen() {
        var sound = switch (kinds.get(kind).style()) {
            case BLAST, BARRAGE -> ModSounds.KI_BLAST;
            case WAVE -> ModSounds.KI_WAVE_FIRE;
            case BOMB -> ModSounds.KI_BOMB_THROW;
            case BURST -> ModSounds.KI_BURST;
            case FLASH -> ModSounds.KI_FLASH;
            case DISC -> ModSounds.KI_DISC_THROW;
        };
        var sounds = minecraft.getSoundManager();
        sounds.play(SimpleSoundInstance.forUI(sound.get(), trim.voice().pitch(), 0.6F));
        if (trim.voice() == MoveTrim.Voice.ELECTRIC) {
            sounds.play(SimpleSoundInstance.forUI(ModSounds.KI_CRACKLE.get(), 1, 0.5F));
        }
    }

    private void copyCode() {
        minecraft.keyboardHandler.setClipboard(MoveCode.of(shown()).write());
        say("code_copied");
    }

    private void pasteCode() {
        var code = MoveCode.read(minecraft.keyboardHandler.getClipboard()).orElse(null);
        if (code == null) {
            say("code_bad");
            return;
        }
        boolean same = kinds.get(kind).id().equals(code.move());
        if (!same && saved == null) {
            for (int i = 0; i < kinds.size(); i++) {
                if (kinds.get(i).id().equals(code.move())) {
                    kind = i;
                    same = true;
                }
            }
        }
        // Someone else's kind of move that is not learned yet still lends its looks.
        name = code.name();
        color = code.color();
        core = code.core();
        trim = code.trim();
        ticks = 0;
        nameBox.setValue(name);
        say(same ? "code_used" : "code_looks");
        rebuildWidgets();
    }

    private void say(String key) {
        message = Component.translatable(KEY + key);
        messageUntil = ticks + 70;
    }

    private void addSlider(int part, String label, java.util.function.DoubleToIntFunction strip) {
        sliders.add(addRenderableWidget(new ClassicSlider(left + 6, top + 180 + part * 14, LEFT_WIDTH, 10,
                Component.translatable(KEY + label), hsb[part], strip, value -> {
                    hsb[part] = (float) value;
                    setColor(Color.HSBtoRGB(hsb[0], hsb[1], hsb[2]) & 0xFFFFFF);
                    for (int i = 0; i < swatches.size(); i++) {
                        swatches.get(i).setSelected((page == Page.CORE ? core : color) == SWATCHES[i]);
                    }
                })));
    }

    private void setColor(int rgb) {
        if (page == Page.CORE) {
            core = rgb;
        } else {
            color = rgb;
        }
    }

    /** Keeps the hue of a grey, so dragging the colour strength down and up again does not lose it. */
    private void readHsb() {
        int rgb = page == Page.CORE ? core : shownColor();
        if ((Color.HSBtoRGB(hsb[0], hsb[1], hsb[2]) & 0xFFFFFF) != rgb) {
            Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, hsb);
        }
    }

    private int shownColor() {
        return MoveCasting.color(minecraft.player,
                PlayerMove.basic(0, kinds.get(kind).id()).styled("", color, core, trim));
    }

    private void chooseKind(int step) {
        kind = Math.floorMod(kind + step, kinds.size());
        ticks = 0;
        rebuildWidgets();
    }

    private void save() {
        var clean = PlayerMove.cleanName(name);
        if (saved == null) {
            awaitedKey = MoveCasting.book(minecraft.player).nextKey();
            ClientPacketDistributor.sendToServer(new SaveMovePayload(SaveMovePayload.NEW, kinds.get(kind).id(), clean,
                    color, core, trim));
        } else {
            ClientPacketDistributor.sendToServer(new SaveMovePayload(saved.key(), saved.move(), clean, color, core,
                    trim));
            onClose();
        }
    }

    @Override
    public void tick() {
        ticks++;
        if (minecraft.player == null || kinds.isEmpty()) {
            onClose();
            return;
        }
        var book = MoveCasting.book(minecraft.player);
        if (awaitedKey >= 0) {
            // Stay on the new move, ready to be levelled up.
            var made = book.moves().stream().filter(move -> move.key() >= awaitedKey).findFirst();
            if (made.isPresent()) {
                var fresh = new MoveEditorScreen(made.get());
                fresh.ticks = ticks;
                fresh.page = page;
                minecraft.setScreen(fresh);
                return;
            }
        }
        if (saved != null) {
            var now = book.find(saved.key());
            if (now.isEmpty()) {
                onClose();
                return;
            }
            saved = now.get();
        }
        refresh();
    }

    private void refresh() {
        levelButtons.forEach((upgrade, button) -> {
            button.setLocked(saved == null || saved.level(upgrade) >= PlayerMove.MAX_LEVEL
                    || ClientPlayerData.getTrainingPoints() < PlayerMove.upgradeCost(saved.level(upgrade)));
            button.setTooltip(Tooltip.create(levelMessage(upgrade)));
        });
        saveButton.setLocked(saved != null && PlayerMove.cleanName(name).equals(saved.name())
                && color == saved.color() && core == saved.core() && trim.equals(saved.trim()));
    }

    private Component levelMessage(Upgrade upgrade) {
        String id = upgrade.name().toLowerCase(Locale.ROOT);
        var about = Component.translatable(KEY + id + ".description");
        if (saved == null) {
            return about.append("\n").append(Component.translatable(KEY + "create_first"));
        }
        int level = saved.level(upgrade);
        if (level >= PlayerMove.MAX_LEVEL) {
            return about.append("\n").append(Component.translatable(KEY + "max_level"));
        }
        int cost = PlayerMove.upgradeCost(level);
        int missing = cost - ClientPlayerData.getTrainingPoints();
        return about.append("\n").append(missing > 0
                ? Component.translatable("screen.dragonblocksuper.profile.need_more", missing)
                : Component.translatable(KEY + "level_cost", cost));
    }

    /** The move as it would be saved now. */
    private PlayerMove shown() {
        var base = saved != null ? saved : PlayerMove.basic(0, kinds.get(kind).id());
        return base.styled(PlayerMove.cleanName(name), color, core, trim);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        g.fill(0, 0, width, height, ClassicUi.DIM);
        ClassicUi.panel(g, left, top, PANEL_WIDTH, PANEL_HEIGHT);
        ClassicUi.header(g, left, top, PANEL_WIDTH);
        ClassicUi.inset(g, left + 6, top + PREVIEW_Y, PANEL_WIDTH - 12, PREVIEW_HEIGHT);
        ClassicUi.inset(g, left + 6, top + LEVEL_Y, LEFT_WIDTH - 32, 15);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        if (minecraft.player == null || kinds.isEmpty()) {
            return;
        }
        var balance = Component.translatable("screen.dragonblocksuper.profile.balance",
                ClientPlayerData.getTrainingPoints());
        ClassicUi.text(g, font, message != null && ticks < messageUntil ? message : title, left + 8, top + 7, PANEL_WIDTH - 24 - font.width(balance), ClassicUi.TEXT);
        ClassicUi.right(g, font, balance, left + PANEL_WIDTH - 8, top + 7, ClassicUi.GOLD);

        Move move = kinds.get(kind);
        var stats = ClientPlayerData.moveStats(shown());
        KiPreview.show(g, minecraft.player, move.style(), trim, stats.chargeTicks(), stats.size(), shownColor(), core,
                ticks + partialTick, left + 7, top + PREVIEW_Y + 1, left + PANEL_WIDTH - 7,
                top + PREVIEW_Y + PREVIEW_HEIGHT - 1);
        drawNumbers(g, stats);

        boolean picker = saved == null && kinds.size() > 1;
        ClassicUi.centered(g, font, Component.translatable(move.translationKey()), left + 6 + LEFT_WIDTH / 2, top + 130,
                LEFT_WIDTH - (picker ? 32 : 4), picker ? ClassicUi.TEXT : ClassicUi.MUTED);
        super.extractRenderState(g, mouseX, mouseY, partialTick);

        for (int i = 0; i < swatches.size(); i++) {
            var swatch = swatches.get(i);
            g.fill(swatch.getX() + 2, swatch.getY() + 2, swatch.getX() + 9, swatch.getY() + 9,
                    0xFF000000 | SWATCHES[i]);
        }
        if (page == Page.STYLE) {
            drawChoice(g, 0, "shape", trim.form().key());
            drawChoice(g, 1, "trail", trim.trail().key());
            drawChoice(g, 2, "sound", trim.voice().key());
        } else if (page == Page.FLAMES) {
            PixelIcon.FLAME.draw(g, left + 8, top + 165, 0xFF000000 | MoveCasting.color(minecraft.player,
                    PlayerMove.basic(0, move.id())));
        }
        for (Upgrade upgrade : Upgrade.values()) {
            drawLevel(g, upgrade, stats);
        }
    }

    private void drawChoice(GuiGraphicsExtractor g, int row, String id, String choice) {
        int x = left + 6;
        int y = top + 163 + row * 18;
        ClassicUi.text(g, font, Component.translatable(KEY + id), x, y + 3, CHOICE_X - 2, ClassicUi.MUTED);
        int from = x + CHOICE_X + 15;
        int to = x + LEFT_WIDTH - 15;
        g.fill(from, y, to, y + 14, ClassicUi.ROW);
        ClassicUi.centered(g, font, Component.translatable(KEY + id + "." + choice), (from + to) / 2, y + 3, to - from - 4,
                ClassicUi.TEXT);
    }

    private void drawNumbers(GuiGraphicsExtractor g, MoveStats stats) {
        int right = left + PANEL_WIDTH - 11;
        int y = top + PREVIEW_Y + 4;
        var effect = kinds.get(kind).style() == MoveStyle.FLASH
                ? Component.translatable(KEY + "blinds", seconds(KiAttacks.flashTicks(shown().power(), 1)))
                : Component.translatable(KEY + "damage", StatReadout.decimal(stats.damage()));
        ClassicUi.right(g, font, effect, right, y, ClassicUi.TEXT);
        ClassicUi.right(g, font, Component.translatable(KEY + "ki", stats.kiCost()), right, y + 10, ClassicUi.GOLD);
        ClassicUi.right(g, font, Component.translatable(KEY + "cooldown", seconds(stats.cooldownTicks())), right, y + 20,
                ClassicUi.MUTED);
        if (stats.chargeTicks() > 0) {
            ClassicUi.right(g, font, Component.translatable(KEY + "charge", seconds(stats.chargeTicks())), right, y + 30,
                    ClassicUi.MUTED);
        }
    }

    private void drawLevel(GuiGraphicsExtractor g, Upgrade upgrade, MoveStats now) {
        int x = left + RIGHT_X;
        int y = top + LEVEL_Y + upgrade.ordinal() * LEVEL_PITCH;
        int level = saved == null ? 0 : saved.level(upgrade);
        boolean open = !levelButtons.get(upgrade).isLocked();
        int width = RIGHT_WIDTH - 23;
        g.fill(x, y, x + width, y + 21, ClassicUi.ROW);
        g.fill(x, y, x + 2, y + 21, open ? ClassicUi.GOLD : ClassicUi.FRAME_SHADOW);
        ClassicUi.text(g, font, Component.translatable(KEY + upgrade.name().toLowerCase(Locale.ROOT)), x + 5, y + 3, 62,
                saved == null ? ClassicUi.DISABLED : ClassicUi.TEXT);
        if (saved != null && level < PlayerMove.MAX_LEVEL) {
            ClassicUi.right(g, font, Component.translatable("screen.dragonblocksuper.profile.cost",
                    PlayerMove.upgradeCost(level)), x + width - 3, y + 3, open ? ClassicUi.GOLD : ClassicUi.WARNING);
            if (!open) {
                PixelIcon.LOCK.draw(g, x + width - 10, y + 12, ClassicUi.WARNING);
            }
        } else if (saved != null) {
            ClassicUi.right(g, font, Component.translatable("screen.dragonblocksuper.profile.max_short"), x + width - 3,
                    y + 3, ClassicUi.GOLD);
        }
        for (int i = 0; i < PlayerMove.MAX_LEVEL; i++) {
            int from = x + 5 + i * 10;
            g.fill(from, y + 14, from + 8, y + 18, i < level ? ClassicUi.GOLD : ClassicUi.OUTLINE);
        }
    }

    private static String seconds(int ticks) {
        return String.format(Locale.ROOT, "%.1f", ticks / 20.0F);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(minecraft.player == null ? null : CharacterScreen.moves());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
