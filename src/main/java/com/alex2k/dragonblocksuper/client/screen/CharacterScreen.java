package com.alex2k.dragonblocksuper.client.screen;

import com.alex2k.dragonblocksuper.ClientConfig;
import com.alex2k.dragonblocksuper.client.FormRadialScreen;
import com.alex2k.dragonblocksuper.client.aura.AuraPainter;
import com.alex2k.dragonblocksuper.client.data.ClientPlayerData;
import com.alex2k.dragonblocksuper.client.form.FormFigure;
import com.alex2k.dragonblocksuper.client.gui.ClassicButton;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.client.gui.FormName;
import com.alex2k.dragonblocksuper.client.gui.PixelIcon;
import com.alex2k.dragonblocksuper.client.input.ModKeyMappings;
import com.alex2k.dragonblocksuper.client.ki.KiPreview;
import com.alex2k.dragonblocksuper.client.story.JournalScreen;
import com.alex2k.dragonblocksuper.client.story.QuestsPage;
import com.alex2k.dragonblocksuper.client.party.ClientParty;
import com.alex2k.dragonblocksuper.client.party.PartyScreen;
import com.alex2k.dragonblocksuper.move.Move;
import com.alex2k.dragonblocksuper.move.MoveBook;
import com.alex2k.dragonblocksuper.move.MoveCasting;
import com.alex2k.dragonblocksuper.move.Moves;
import com.alex2k.dragonblocksuper.move.PlayerMove;
import com.alex2k.dragonblocksuper.network.FormSelectionPayload;
import com.alex2k.dragonblocksuper.network.FormWheelPayload;
import com.alex2k.dragonblocksuper.network.LearnAbilityPayload;
import com.alex2k.dragonblocksuper.network.RaiseSkillPayload;
import com.alex2k.dragonblocksuper.network.MoveActionPayload;
import com.alex2k.dragonblocksuper.network.RedeemAttributePayload;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.ability.Ability;
import com.alex2k.dragonblocksuper.player.ability.AbilityBook;
import com.alex2k.dragonblocksuper.player.ability.SkillLevels;
import com.alex2k.dragonblocksuper.player.sense.KiSense;
import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.dodge.Dodge;
import com.alex2k.dragonblocksuper.player.form.PlayerForm;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.alex2k.dragonblocksuper.player.guard.Guard;
import com.alex2k.dragonblocksuper.player.progression.AttributeProgressionService;
import com.alex2k.dragonblocksuper.player.progression.AttributeType;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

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
    private static final int CARDS_Y = 42;
    private static final int CARDS_END = 221;
    private static final int FORMS_BUTTON_Y = 197;
    private static final int MOVE_ROW = 29;
    private static final int FORM_ROW = 46;

    /** These have cards of their own that show live numbers. */
    private static final List<Identifier> BUILT_IN_SKILLS =
            List.of(Abilities.FLIGHT.id(), Abilities.DODGE.id(), Abilities.BLOCK.id(), Abilities.KI_SENSE.id(),
                    Abilities.IMAGE_TRAINING.id());

    private enum Tab { STATS, SKILLS, MOVES, FORMS, QUESTS }

    private final EnumMap<AttributeType, ClassicButton> upgradeButtons = new EnumMap<>(AttributeType.class);
    private final EnumMap<AttributeType, Long> tooltipState = new EnumMap<>(AttributeType.class);
    private Tab tab = Tab.STATS;
    private ClassicButton lookButton;
    private ClassicButton settingsButton;
    private ClassicButton partyButton;
    private final List<Card> cards = new ArrayList<>();
    private final List<MoveRow> moveRows = new ArrayList<>();
    private final List<FormRow> formRows = new ArrayList<>();
    private final Map<Ability, ClassicButton> learnButtons = new LinkedHashMap<>();
    private final Map<Ability, ClassicButton> raiseButtons = new LinkedHashMap<>();
    // Cards that do not fit are scrolled to, one at a time.
    private int firstCard;
    private int cardCount;
    private int cardsEnd;
    private int nextCard;
    private boolean moreBelow;
    private AbilityBook shownBook = AbilityBook.EMPTY;
    private MoveBook shownMoves = MoveBook.EMPTY;
    private FormState shownForms = FormState.NONE;
    private int left;
    private int top;

    public CharacterScreen() {
        super(Component.translatable(KEY + "title"));
    }

    /** Opens on the moves, for coming back from the editor. */
    static CharacterScreen moves() {
        var screen = new CharacterScreen();
        screen.tab = Tab.MOVES;
        return screen;
    }

    /** Opens on the transformations, for arranging the wheel. */
    public static CharacterScreen forms() {
        var screen = new CharacterScreen();
        screen.tab = Tab.FORMS;
        return screen;
    }

    @Override
    protected void init() {
        left = (width - PANEL_WIDTH) / 2;
        top = (height - PANEL_HEIGHT) / 2;
        upgradeButtons.clear();
        tooltipState.clear();
        cards.clear();
        moveRows.clear();
        formRows.clear();
        learnButtons.clear();
        shownBook = minecraft.player == null ? AbilityBook.EMPTY : Abilities.book(minecraft.player);
        shownMoves = minecraft.player == null ? MoveBook.EMPTY : MoveCasting.book(minecraft.player);

        shownForms = FormState.of(minecraft.player);
        // Transformations are a surprise until the first one.
        var pages = new ArrayList<>(List.of(Tab.values()));
        if (shownForms.unlocked().isEmpty()) {
            pages.remove(Tab.FORMS);
            tab = tab == Tab.FORMS ? Tab.STATS : tab;
        }
        for (int i = 0; i < pages.size(); i++) {
            int from = i * (TABLE_WIDTH + 1) / pages.size();
            addTab(pages.get(i), left + TABLE_X + from, (i + 1) * (TABLE_WIDTH + 1) / pages.size() - 1 - from);
        }
        if (tab == Tab.STATS) {
            for (AttributeType attribute : AttributeType.values()) {
                ClassicButton button = new ClassicButton(left + TABLE_X + 187, rowY(attribute) + 1, 19, 19,
                        Component.literal("+"), ClassicButton.Style.NORMAL,
                        pressed -> ClientPacketDistributor.sendToServer(new RedeemAttributePayload(attribute)),
                        ignored -> upgradeMessage(attribute).copy().append(". ")
                                .append(effect(attribute)));
                upgradeButtons.put(attribute, addRenderableWidget(button));
            }
        } else if (tab == Tab.SKILLS) {
            buildSkills();
        } else if (tab == Tab.MOVES) {
            buildMoves();
        } else if (tab == Tab.FORMS) {
            buildForms();
        } else {
            // The story is optional, so its on-screen tracker is too.
            boolean shown = ClientConfig.SHOW_STORY_TRACKER.get();
            addRenderableWidget(new ClassicButton(left + TABLE_X, top + FORMS_BUTTON_Y, TABLE_WIDTH / 2 - 2, 20,
                    Component.translatable("screen.dragonblocksuper.journal.title"), ClassicButton.Style.PRIMARY,
                    pressed -> minecraft.setScreen(new JournalScreen(this))));
            addRenderableWidget(new ClassicButton(left + TABLE_X + TABLE_WIDTH / 2 + 1, top + FORMS_BUTTON_Y,
                    TABLE_WIDTH - TABLE_WIDTH / 2 - 1, 20,
                    Component.translatable("screen.dragonblocksuper.quests." + (shown ? "hide" : "show")),
                    ClassicButton.Style.NORMAL, pressed -> {
                        ClientConfig.SHOW_STORY_TRACKER.set(!shown);
                        ClientConfig.SHOW_STORY_TRACKER.save();
                        rebuildWidgets();
                    }));
        }
        addLookButton();
        refreshButtons();
    }

    /** In the corner of the figure: change hair, face, clothes and colours at any time. */
    private void addLookButton() {
        var name = Component.translatable("screen.dragonblocksuper.creator.edit_title");
        var button = new ClassicButton(left + 78, top + 24, 14, 14, Component.empty(), ClassicButton.Style.NORMAL,
                pressed -> minecraft.setScreen(CharacterCreatorScreen.edit(
                        minecraft.player.getData(ModAttachments.CHARACTER_APPEARANCE))),
                ignored -> name.copy());
        button.setTooltip(Tooltip.create(name));
        lookButton = addRenderableWidget(button);
        var settings = Component.translatable("screen.dragonblocksuper.settings.title");
        var gear = new ClassicButton(left + 8, top + 24, 14, 14, Component.empty(), ClassicButton.Style.NORMAL,
                pressed -> minecraft.setScreen(new SettingsScreen(this)), ignored -> settings.copy());
        gear.setTooltip(Tooltip.create(settings));
        settingsButton = addRenderableWidget(gear);
        partyButton = null;
        if (ClientParty.isUseful()) {
            var friends = Component.translatable("screen.dragonblocksuper.party.title");
            var open = new ClassicButton(left + 8, top + 41, 14, 14, Component.empty(), ClassicButton.Style.NORMAL,
                    pressed -> minecraft.setScreen(new PartyScreen(this)), ignored -> friends.copy());
            open.setTooltip(Tooltip.create(friends));
            partyButton = addRenderableWidget(open);
        }
    }

    private void addTab(Tab page, int x, int width) {
        var button = new ClassicButton(x, top + 22, width, 16,
                Component.translatable(KEY + page.name().toLowerCase(Locale.ROOT)), ClassicButton.Style.TAB,
                pressed -> {
                    if (tab != page) {
                        tab = page;
                        firstCard = 0;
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
        // Being taught or learning something changes which cards and buttons there are.
        if (minecraft.player != null && !Abilities.book(minecraft.player).equals(shownBook)) {
            if (!Abilities.book(minecraft.player).taught().equals(shownBook.taught())) {
                firstCard = 0;
            }
            rebuildWidgets();
        } else if (tab == Tab.MOVES && minecraft.player != null
                && !MoveCasting.book(minecraft.player).equals(shownMoves)) {
            rebuildWidgets();
        } else if (!FormState.of(minecraft.player).equals(shownForms)) {
            rebuildWidgets();
        } else if (tab == Tab.SKILLS && !levels().equals(shownLevels)) {
            rebuildWidgets();
        }
        refreshButtons();
    }

    private void refreshButtons() {
        learnButtons.forEach((ability, button) -> {
            int missing = ability.cost() - ClientPlayerData.getTrainingPoints();
            button.setLocked(missing > 0);
            button.setTooltip(Tooltip.create(missing > 0 ? Component.translatable(KEY + "need_more", missing)
                    : Component.translatable(KEY + "learn_tooltip", Component.translatable(ability.translationKey()),
                            ability.cost())));
        });
        raiseButtons.forEach((skill, button) -> {
            int next = SkillLevels.of(minecraft.player, skill) + 1;
            int missing = SkillLevels.cost(skill, next) - ClientPlayerData.getTrainingPoints();
            button.setLocked(missing > 0);
            button.setTooltip(Tooltip.create(missing > 0 ? Component.translatable(KEY + "need_more", missing)
                    : Component.translatable(KEY + "raise_tooltip", Component.translatable(skill.translationKey()), next,
                            SkillLevels.cost(skill, next))));
        });
        upgradeButtons.forEach((attribute, button) -> {
            button.setLocked(!affordable(attribute));
            long state = ((long) ClientPlayerData.getAttribute(attribute) << 32) ^ ClientPlayerData.getTrainingPoints();
            Long previous = tooltipState.put(attribute, state);
            if (previous == null || previous != state) {
                button.setTooltip(Tooltip.create(upgradeMessage(attribute)));
            }
        });
    }

    private static Component effect(AttributeType attribute) {
        String flight = attribute == AttributeType.AGILITY && StatReadout.knowsFlight() ? "_flight" : "";
        return Component.translatable(KEY + "effect." + name(attribute) + flight);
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
        } else if (tab == Tab.QUESTS) {
            QuestsPage.draw(g, font, left + TABLE_X, top + CARDS_Y, TABLE_WIDTH, top + FORMS_BUTTON_Y - 2);
        } else {
            drawCards(g, mouseX, mouseY);
        }
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        if (partyButton != null) {
            boolean asked = ClientParty.party().invitedBy().isPresent() || ClientParty.party().challenger().isPresent();
            PixelIcon.PARTY.draw(g, partyButton.getX() + 4, partyButton.getY() + 3, asked ? ClassicUi.GOLD : ClassicUi.TEXT);
        }
        PixelIcon.GEAR.draw(g, settingsButton.getX() + 4, settingsButton.getY() + 3, ClassicUi.TEXT);
        PixelIcon.SHIRT.draw(g, lookButton.getX() + 4, lookButton.getY() + 3, ClassicUi.TEXT);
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
        int lines = drawWrapped(g, effect(attribute), x + 4, y + 2, 2,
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

    /** The player's own versions first, then what they were taught but have not learned. */
    private void buildMoves() {
        var player = minecraft.player;
        if (player == null) {
            return;
        }
        startCards(FORMS_BUTTON_Y - 2);
        for (PlayerMove move : shownMoves.moves()) {
            int offset = place(MOVE_ROW);
            if (offset >= 0) {
                moveRows.add(new MoveRow(offset, move));
                addMoveButtons(offset, move);
            }
        }
        for (Move move : Moves.all()) {
            var ability = Abilities.find(move.id()).orElseThrow();
            if (shownBook.knows(ability) && !shownBook.has(ability)) {
                addAbilityCard(44, PixelIcon.WILLPOWER, ability,
                        () -> Component.translatable(ability.descriptionKey()), () -> null);
            }
        }
        boolean any = Moves.all().stream().anyMatch(move -> Abilities.hasLearned(player, move.id()));
        boolean full = shownMoves.moves().size() >= MoveBook.MAX_MOVES;
        var create = new ClassicButton(left + TABLE_X, top + FORMS_BUTTON_Y, TABLE_WIDTH, 20,
                Component.translatable(KEY + "create_move", shownMoves.moves().size(), MoveBook.MAX_MOVES),
                ClassicButton.Style.PRIMARY, pressed -> minecraft.setScreen(new MoveEditorScreen(null)));
        create.setLocked(!any || full);
        create.setTooltip(Tooltip.create(Component.translatable(KEY
                + (!any ? "create_none" : full ? "create_full" : "create_tooltip"))));
        addRenderableWidget(create);
    }

    private void addMoveButtons(int offset, PlayerMove move) {
        int y = top + offset + 14;
        int x = left + TABLE_X + 28;
        for (int slot = 0; slot < MoveBook.SLOTS; slot++) {
            int target = slot;
            boolean here = shownMoves.slotOf(move.key()) == slot;
            var tooltip = Component.translatable(KEY + (here ? "slot_clear" : "slot_set"), slot + 1,
                    ModKeyMappings.MOVE_SLOTS.get(slot).getTranslatedKeyMessage());
            var button = new ClassicButton(x + slot * 17, y, 15, 13, Component.literal(Integer.toString(slot + 1)),
                    ClassicButton.Style.CHOICE, pressed -> ClientPacketDistributor.sendToServer(
                            new MoveActionPayload(MoveActionPayload.Action.EQUIP, move.key(), target)),
                    ignored -> move.displayName().copy().append(". ").append(tooltip));
            button.setSelected(here);
            button.setTooltip(Tooltip.create(tooltip));
            addRenderableWidget(button);
        }
        addRenderableWidget(new ClassicButton(left + TABLE_X + TABLE_WIDTH - 42, y, 40, 13,
                Component.translatable(KEY + "edit_move"), ClassicButton.Style.NORMAL,
                pressed -> minecraft.setScreen(new MoveEditorScreen(move)),
                message -> message.get().append(" ").append(move.displayName())));
    }

    private void drawMoveRow(GuiGraphicsExtractor g, MoveRow row) {
        int x = left + TABLE_X;
        int y = top + row.offset();
        PlayerMove own = row.move();
        boolean ready = shownMoves.slotOf(own.key()) >= 0;
        g.fill(x, y, x + TABLE_WIDTH, y + MOVE_ROW, ClassicUi.ROW);
        g.fill(x, y, x + 2, y + MOVE_ROW, ready ? ClassicUi.GOLD : ClassicUi.FRAME_SHADOW);
        ClassicUi.inset(g, x + 4, y + 4, 21, 21);
        var stats = ClientPlayerData.moveStats(own);
        if (stats == null) {
            ClassicUi.text(g, font, Component.translatable(KEY + "missing_move"), x + 28, y + 4, 176,
                    ClassicUi.DISABLED);
            return;
        }
        var style = Moves.find(own.move()).orElseThrow().style();
        KiPreview.icon(g, x + 5, y + 5, 19, style, own.trim(), MoveCasting.color(minecraft.player, own), own.core(), 1);
        var cost = Component.translatable(KEY + "move_cost", stats.kiCost());
        ClassicUi.right(g, font, cost, x + TABLE_WIDTH - 4, y + 4, ClassicUi.GOLD);
        ClassicUi.text(g, font, own.displayName(), x + 28, y + 4, TABLE_WIDTH - 38 - font.width(cost), ClassicUi.TEXT);
        ClassicUi.text(g, font, Component.translatable(KEY + "move_damage", StatReadout.decimal(stats.damage())),
                x + 98, y + 17, 66, ClassicUi.MUTED);
    }

    /** One of the mod's own skills as it is now, or null if the player was not taught it or an edit disabled it. */
    private @Nullable Ability taught(Ability skill) {
        return Abilities.find(skill.id()).filter(shownBook::knows).orElse(null);
    }

    private Map<Identifier, Integer> shownLevels = Map.of();

    private Map<Identifier, Integer> levels() {
        return minecraft.player == null ? Map.of()
                : minecraft.player.getExistingData(ModAttachments.SKILL_LEVELS).orElse(Map.of());
    }

    /** Everything a fighter can do that is not an attack. */
    private void buildSkills() {
        shownLevels = Map.copyOf(levels());
        startCards(CARDS_END);
        var flight = taught(Abilities.FLIGHT);
        if (flight != null) {
            addAbilityCard(44, PixelIcon.FLIGHT, flight,
                    () -> Component.translatable(KEY + "flight_details",
                            minecraft.options.keyJump.getTranslatedKeyMessage(),
                            minecraft.options.keySprint.getTranslatedKeyMessage()),
                    () -> {
                        int maxKi = Math.max(1, ClientPlayerData.getMaxKi());
                        float effort = ClientPlayerData.getKiEffort();
                        return Component.translatable(KEY + "flight_cost",
                                String.format(Locale.ROOT, "%.1f", PlayerStatCalculator.getFlightDrain(maxKi, false, effort)),
                                String.format(Locale.ROOT, "%.1f", PlayerStatCalculator.getFlightDrain(maxKi, true, effort)));
                    });
        }
        var dodge = taught(Abilities.DODGE);
        if (dodge != null) {
            addAbilityCard(44, PixelIcon.DODGE, dodge,
                    () -> Component.translatable(KEY + "dodge_details", ModKeyMappings.DODGE.getTranslatedKeyMessage()),
                    () -> Component.translatable(KEY + "dodge_cost",
                            PlayerStatCalculator.getDodgeCost(ClientPlayerData.getMaxKi(), ClientPlayerData.getKiEffort()),
                            String.format(Locale.ROOT, "%.1f", Dodge.COOLDOWN.value() / 20)));
        }
        var block = taught(Abilities.BLOCK);
        if (block != null) {
            addAbilityCard(44, PixelIcon.BLOCK, block,
                    () -> Component.translatable(KEY + "block_details", ModKeyMappings.BLOCK.getTranslatedKeyMessage()),
                    () -> Component.translatable(KEY + "block_cost", Math.round(Guard.REDUCTION.value())));
        }
        var sense = taught(Abilities.KI_SENSE);
        if (sense != null) {
            addAbilityCard(53, PixelIcon.SENSE, sense,
                    () -> Component.translatable(KEY + "sense_details", ModKeyMappings.KI_SENSE.getTranslatedKeyMessage(),
                            KiSense.range(Math.max(1, SkillLevels.of(minecraft.player, sense)))),
                    () -> {
                        int level = Math.max(1, SkillLevels.of(minecraft.player, sense));
                        return level >= SkillLevels.most(sense) ? Component.translatable(KEY + "sense_level." + level)
                                : Component.translatable(KEY + "sense_next", Component.translatable(KEY + "sense_level." + (level + 1)),
                                        KiSense.range(level + 1));
                    });
        }
        var image = taught(Abilities.IMAGE_TRAINING);
        if (image != null) {
            addAbilityCard(44, PixelIcon.MEDITATE, image, () -> Component.translatable(KEY + "image_details"), () -> null);
        }
        for (Ability ability : Abilities.all()) {
            if (ability.kind() == Ability.Kind.SKILL && !BUILT_IN_SKILLS.contains(ability.id()) && shownBook.knows(ability)) {
                addAbilityCard(44, PixelIcon.CONTROL, ability,
                        () -> Component.translatable(ability.descriptionKey()), () -> null);
            }
        }
        addCard(44, PixelIcon.SPIRIT, Component.translatable(KEY + "charge"),
                () -> Component.translatable(KEY + "charge_details",
                        ModKeyMappings.CHARGE_KI.getTranslatedKeyMessage(),
                        ModKeyMappings.RAISE_RELEASE.getTranslatedKeyMessage(),
                        ModKeyMappings.LOWER_RELEASE.getTranslatedKeyMessage()));
    }

    /** Every unlocked form, in the order they were added to the game. Their place on the wheel is on the button. */
    private void buildForms() {
        startCards(FORMS_BUTTON_Y - 2);
        for (PlayerForm form : shownForms.unlocked()) {
            int offset = place(FORM_ROW);
            if (offset >= 0) {
                formRows.add(new FormRow(offset, form));
                addFormButtons(offset, form);
            }
        }
        addRenderableWidget(new ClassicButton(left + TABLE_X, top + FORMS_BUTTON_Y, TABLE_WIDTH, 20,
                Component.translatable(KEY + "open_forms", shownForms.wheel().size(), PlayerForms.WHEEL_SIZE),
                ClassicButton.Style.PRIMARY, pressed -> minecraft.setScreen(new FormRadialScreen())));
    }

    private void addFormButtons(int offset, PlayerForm form) {
        int x = left + TABLE_X + 42;
        int y = top + offset + 30;
        var name = Component.translatable(form.translationKey());
        int spot = shownForms.wheel().indexOf(form);
        boolean pinned = spot >= 0;
        boolean full = !pinned && shownForms.wheel().size() >= PlayerForms.WHEEL_SIZE;
        var label = pinned ? Component.translatable(KEY + "form_pinned", spot + 1) : Component.translatable(KEY + "form_pin");
        var pin = formButton(x, y, 62, label, name, pinned ? "form_unpin_tooltip" : full ? "form_full" : "form_pin_tooltip",
                () -> arrange(form, pinned ? -1 : shownForms.wheel().size()));
        pin.setSelected(pinned);
        pin.setLocked(full);
        if (pinned) {
            formButton(x + 65, y, 14, Component.literal("<"), name, "form_earlier", () -> arrange(form, spot - 1))
                    .setLocked(spot == 0);
            formButton(x + 81, y, 14, Component.literal(">"), name, "form_later", () -> arrange(form, spot + 1))
                    .setLocked(spot == shownForms.wheel().size() - 1);
        }
        boolean chosen = form.equals(shownForms.selected());
        formButton(x + 99, y, 63, Component.translatable(KEY + (chosen ? "form_selected" : "form_select")), name,
                "form_select_tooltip", () -> ClientPacketDistributor.sendToServer(new FormSelectionPayload(form.id())))
                .setSelected(chosen);
    }

    private ClassicButton formButton(int x, int y, int width, Component label, Component form, String tooltip,
                                     Runnable action) {
        var text = Component.translatable(KEY + tooltip, ModKeyMappings.SUPER_SAIYAN.getTranslatedKeyMessage());
        var button = new ClassicButton(x, y, width, 13, label,
                width > 20 ? ClassicButton.Style.CHOICE : ClassicButton.Style.NORMAL, pressed -> action.run(),
                ignored -> form.copy().append(". ").append(text));
        button.setTooltip(Tooltip.create(text));
        return addRenderableWidget(button);
    }

    /** Puts a form at a place on the wheel, or takes it off for a place below 0. */
    private void arrange(PlayerForm form, int place) {
        var wheel = new ArrayList<>(shownForms.wheel());
        wheel.remove(form);
        if (place >= 0) {
            wheel.add(Math.min(place, wheel.size()), form);
        }
        ClientPacketDistributor.sendToServer(new FormWheelPayload(wheel.stream().map(PlayerForm::id).toList()));
    }

    private void drawFormRow(GuiGraphicsExtractor g, FormRow row, int mouseX, int mouseY) {
        int x = left + TABLE_X;
        int y = top + row.offset();
        var form = row.form();
        boolean active = form.equals(PlayerForms.active(minecraft.player).orElse(null));
        boolean pinned = shownForms.wheel().contains(form);
        g.fill(x, y, x + TABLE_WIDTH, y + FORM_ROW, ClassicUi.ROW);
        g.fill(x, y, x + 2, y + FORM_ROW, pinned ? ClassicUi.GOLD : ClassicUi.FRAME_SHADOW);
        ClassicUi.inset(g, x + 4, y + 2, 34, FORM_ROW - 4);
        AuraPainter.preview(g, form.auraColor(), x + 21, y + FORM_ROW - 6, 15, x + 5, y + 3, x + 37, y + FORM_ROW - 3);
        FormFigure.draw(g, minecraft.player, form, 16, 16.5F, x + 5, y + 3, x + 37, y + FORM_ROW - 3);

        float mastered = PlayerForms.mastery(minecraft.player, form);
        var power = form.power(mastered);
        int seconds = PlayerForms.seconds(minecraft.player, form);
        float control = form.control(seconds);
        // Rounded down, so it only says 100 when it is done.
        var mastery = control >= 1 ? Component.translatable(KEY + "form_free")
                : mastered >= 1 && form.controlSeconds() > form.masterySeconds()
                ? Component.translatable(KEY + "form_control", (int) (control * 100))
                : Component.translatable(KEY + "form_mastery", (int) (mastered * 100));
        ClassicUi.right(g, font, mastery, x + TABLE_WIDTH - 4, y + 4, control > 0 ? ClassicUi.CYAN : ClassicUi.GOLD);
        int room = TABLE_WIDTH - 52 - font.width(mastery);
        ClassicUi.text(g, font, FormName.fitting(font, form, room), x + 42, y + 4, room, active ? ClassicUi.CYAN : ClassicUi.TEXT);
        // The same signs as strength, block and agility elsewhere.
        int at = drawPower(g, PixelIcon.STRENGTH, FormRadialScreen.multiplier(power), x + 42, y + 16);
        at = drawPower(g, PixelIcon.BLOCK, FormRadialScreen.taken(power), at, y + 16);
        drawPower(g, PixelIcon.AGILITY, FormRadialScreen.speed(power), at, y + 16);
        int from = x + 42;
        int to = x + TABLE_WIDTH - 4;
        g.fill(from, y + 26, to, y + 28, ClassicUi.INSET);
        g.fill(from, y + 26, from + Math.round((to - from) * mastered), y + 28, ClassicUi.GOLD);
        g.fill(from, y + 26, from + Math.round((to - from) * control), y + 28, ClassicUi.CYAN);
        if (mouseX >= from && mouseX < to && mouseY >= y + 2 && mouseY < y + 29) {
            g.setTooltipForNextFrame(font, font.split(masteryDetails(form, seconds), 190), mouseX, mouseY);
        }
    }

    private static Component masteryDetails(PlayerForm form, int seconds) {
        float mastered = Math.min(1, seconds / (float) form.masterySeconds());
        float effort = ClientPlayerData.getKiEffort();
        float drain = form.drain(seconds) * effort;
        String stage = mastered < 1 ? "form_growing" : drain == 0 ? "form_controlled"
                : form.controlSeconds() > 0 ? "form_controlling" : "form_mastered";
        return Component.translatable(KEY + stage, FormRadialScreen.multiplier(form.power(mastered)),
                FormRadialScreen.multiplier(form.power(1)), percent(drain), percent(form.masteredDrainFraction() * effort));
    }

    private static String percent(float share) {
        return String.format(Locale.ROOT, "%.1f%%", share * 100);
    }

    private int drawPower(GuiGraphicsExtractor g, PixelIcon icon, String value, int x, int y) {
        icon.draw(g, x, y, ClassicUi.CYAN);
        g.text(font, value, x + 10, y, ClassicUi.MUTED);
        return x + 18 + font.width(value);
    }

    private void startCards(int end) {
        cardCount = 0;
        cardsEnd = end;
        nextCard = CARDS_Y;
        moreBelow = false;
    }

    /** Space for the next card, or -1 if it is scrolled out of view. Only whole cards are shown. */
    private int place(int height) {
        int index = cardCount++;
        if (index < firstCard || moreBelow) {
            return -1;
        }
        if (nextCard + height > cardsEnd) {
            moreBelow = true;
            return -1;
        }
        int offset = nextCard;
        nextCard += height + 4;
        return offset;
    }

    private boolean scrollCards(int step) {
        if (tab != Tab.SKILLS && tab != Tab.MOVES && tab != Tab.FORMS || (step > 0 ? !moreBelow : firstCard == 0)) {
            return false;
        }
        firstCard += step;
        rebuildWidgets();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return scrollY != 0 && scrollCards(scrollY < 0 ? 1 : -1)
                || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int step = event.key() == GLFW.GLFW_KEY_PAGE_DOWN ? 1 : event.key() == GLFW.GLFW_KEY_PAGE_UP ? -1 : 0;
        return step != 0 && scrollCards(step) || super.keyPressed(event);
    }

    private void addCard(int height, PixelIcon icon, Component name, Supplier<Component> detail) {
        int offset = place(height);
        if (offset >= 0) {
            cards.add(new Card(offset, height, icon, name, detail, () -> null, 0));
        }
    }

    private void addAbilityCard(int height, PixelIcon icon, Ability ability,
                                Supplier<Component> detail, Supplier<Component> extra) {
        int offset = place(height);
        if (offset < 0) {
            return;
        }
        int buttonWidth = 0;
        if (!shownBook.has(ability)) {
            buttonWidth = 86;
            var button = new ClassicButton(left + TABLE_X + TABLE_WIDTH - buttonWidth - 2, top + offset + 2,
                    buttonWidth, 13, Component.translatable(KEY + "learn", ability.cost()), ClassicButton.Style.NORMAL,
                    pressed -> ClientPacketDistributor.sendToServer(new LearnAbilityPayload(ability.id())));
            learnButtons.put(ability, addRenderableWidget(button));
        }
        Component name = Component.translatable(ability.translationKey());
        int level = SkillLevels.of(minecraft.player, ability);
        if (level > 0 && SkillLevels.most(ability) > 1) {
            name = Component.translatable(KEY + "skill_level", name, level, SkillLevels.most(ability));
            if (level < SkillLevels.most(ability)) {
                buttonWidth = 86;
                var button = new ClassicButton(left + TABLE_X + TABLE_WIDTH - buttonWidth - 2, top + offset + 2, buttonWidth, 13,
                        Component.translatable(KEY + "raise", SkillLevels.cost(ability, level + 1)), ClassicButton.Style.NORMAL,
                        pressed -> ClientPacketDistributor.sendToServer(new RaiseSkillPayload(ability.id(), level + 1)));
                raiseButtons.put(ability, addRenderableWidget(button));
            }
        }
        cards.add(new Card(offset, height, icon, name, detail, extra, buttonWidth));
    }

    private void drawCards(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        for (Card card : cards) {
            drawCard(g, card.offset(), card.height(), card.icon(), card.name(), card.detail().get(),
                    card.extra().get(), card.buttonWidth());
        }
        for (MoveRow row : moveRows) {
            drawMoveRow(g, row);
        }
        for (FormRow row : formRows) {
            drawFormRow(g, row, mouseX, mouseY);
        }
        if (firstCard > 0 || moreBelow) {
            int x = left + TABLE_X + TABLE_WIDTH + 1;
            int height = cardsEnd - CARDS_Y;
            int thumb = height * (cards.size() + moveRows.size() + formRows.size()) / cardCount;
            int y = top + CARDS_Y + height * firstCard / cardCount;
            g.fill(x, top + CARDS_Y, x + 2, top + cardsEnd, ClassicUi.FRAME_SHADOW);
            g.fill(x, y, x + 2, moreBelow ? y + thumb : top + cardsEnd, ClassicUi.GOLD);
        }
        if (tab == Tab.MOVES && cardCount == 0) {
            drawWrapped(g, Component.translatable(KEY + "no_moves"), left + TABLE_X + 4, top + 44, 3, ClassicUi.MUTED);
        }
    }

    private void drawCard(GuiGraphicsExtractor g, int offset, int height, PixelIcon icon, Component name,
                          Component detail, Component extra, int buttonWidth) {
        int x = left + TABLE_X;
        int y = top + offset;
        g.fill(x, y, x + TABLE_WIDTH, y + height, ClassicUi.ROW);
        g.fill(x, y, x + 2, y + height, ClassicUi.CYAN);
        icon.draw(g, x + 6, y + 4, ClassicUi.CYAN);
        ClassicUi.text(g, font, name, x + 17, y + 4, TABLE_WIDTH - 21 - buttonWidth, ClassicUi.TEXT);
        int lines = drawWrapped(g, detail, x + 6, y + 16, 3, ClassicUi.MUTED);
        if (extra != null) {
            drawWrapped(g, extra, x + 6, y + 16 + lines * 9, Math.max(1, (height - 16) / 9 - lines),
                    ClassicUi.GOLD);
        }
    }

    private record Card(int offset, int height, PixelIcon icon, Component name, Supplier<Component> detail,
                        Supplier<Component> extra, int buttonWidth) {
    }

    private record MoveRow(int offset, PlayerMove move) {
    }

    private record FormRow(int offset, PlayerForm form) {
    }

    /** Everything about transformations that changes the buttons. */
    private record FormState(List<PlayerForm> unlocked, List<PlayerForm> wheel, PlayerForm selected) {
        private static final FormState NONE = new FormState(List.of(), List.of(), null);

        private static FormState of(Player player) {
            return player == null ? NONE : new FormState(PlayerForms.unlocked(player), PlayerForms.wheel(player),
                    PlayerForms.selected(player).orElse(null));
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
