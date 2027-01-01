package com.alex2k.dragonblocksuper.client.story;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.gui.ClassicButton;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.client.gui.PixelIcon;
import com.alex2k.dragonblocksuper.entity.ModEntities;
import com.alex2k.dragonblocksuper.network.JournalPayload;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.data.Journey;
import com.alex2k.dragonblocksuper.story.encounter.ImageTraining;
import com.alex2k.dragonblocksuper.story.Challenges;
import com.alex2k.dragonblocksuper.story.Places;
import com.alex2k.dragonblocksuper.story.Quest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** What happened so far: the story to read again, the people in it, the places found, and fights to have once more. */
public final class JournalScreen extends Screen {
    private static final String KEY = "screen.dragonblocksuper.journal.";
    private static final int WIDTH = 304;
    private static final int HEIGHT = 216;
    private static final int LIST_WIDTH = 100;
    private static final int LIST_ROW = 18;
    private static final int CONTENT_Y = 42;
    private static final int MAP_WIDTH = 184;

    private enum Page { STORY, PEOPLE, MAP, FIGHTS, MIND }

    /** Who is who. Others, from addons, appear without a picture. */
    private static final Map<String, EntityType<? extends LivingEntity>> FACES = new HashMap<>();

    private static Page page = Page.STORY;

    private final @Nullable Screen parent;
    private int left;
    private int top;
    private int listScroll;
    private int textScroll;
    private Identifier quest;
    private Identifier person;
    private List<FormattedCharSequence> text = List.of();
    private final Map<Identifier, LivingEntity> models = new HashMap<>();

    public JournalScreen(@Nullable Screen parent) {
        super(Component.translatable(KEY + "title"));
        this.parent = parent;
    }

    private int contentHeight() {
        return HEIGHT - CONTENT_Y - 8;
    }

    private int listRows() {
        return contentHeight() / LIST_ROW;
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        for (var tab : Page.values()) {
            var button = new ClassicButton(left + 6 + tab.ordinal() * 59, top + 22, 56, 16,
                    Component.translatable(KEY + tab.name().toLowerCase(java.util.Locale.ROOT)), ClassicButton.Style.TAB,
                    pressed -> {
                        page = tab;
                        listScroll = 0;
                        textScroll = 0;
                        rebuildWidgets();
                    });
            button.setSelected(page == tab);
            addRenderableWidget(button);
        }
        var close = new ClassicButton(left + WIDTH - 62, top + 3, 56, 14, Component.translatable("gui.back"),
                ClassicButton.Style.NORMAL, pressed -> onClose());
        addRenderableWidget(close);
        text = List.of();
        switch (page) {
            case STORY -> buildStory();
            case PEOPLE -> buildPeople();
            case MAP -> buildMap();
            case FIGHTS -> buildFights();
            case MIND -> buildMind();
        }
    }

    private void list(List<Identifier> entries, java.util.function.Function<Identifier, Component> name,
                      @Nullable Identifier chosen, java.util.function.Consumer<Identifier> choose) {
        listScroll = Math.clamp(listScroll, 0, Math.max(0, entries.size() - listRows()));
        for (int i = 0; i < Math.min(listRows(), entries.size() - listScroll); i++) {
            var id = entries.get(i + listScroll);
            var label = name.apply(id);
            var button = new ClassicButton(left + 7, top + CONTENT_Y + i * LIST_ROW, LIST_WIDTH, LIST_ROW - 2, label,
                    ClassicButton.Style.CHOICE, pressed -> {
                        choose.accept(id);
                        textScroll = 0;
                        rebuildWidgets();
                    });
            button.setSelected(id.equals(chosen));
            if (font.width(label) > LIST_WIDTH - 8) {
                button.setTooltip(Tooltip.create(label));
            }
            addRenderableWidget(button);
        }
    }

    // Story

    /** Finished quests in order, then the one under way. */
    private static List<Identifier> quests() {
        var progress = ClientStory.progress();
        var all = new ArrayList<Identifier>();
        progress.completed().stream().filter(id -> ClientStory.quest(id).isPresent()).forEach(all::add);
        progress.quest().filter(id -> ClientStory.quest(id).isPresent() && !all.contains(id)).ifPresent(all::add);
        return all;
    }

    /** How many steps of a quest the player has behind them. */
    private static int stepsDone(Identifier id) {
        var progress = ClientStory.progress();
        return progress.completed().contains(id) ? ClientStory.quest(id).map(found -> found.steps().size()).orElse(0)
                : progress.quest().filter(id::equals).isPresent() ? Math.max(0, progress.step()) : 0;
    }

    private void buildStory() {
        var all = quests();
        if (quest == null || !all.contains(quest)) {
            quest = all.isEmpty() ? null : all.getLast();
        }
        list(all, id -> Component.translatable(Quest.titleKey(id)), quest, id -> quest = id);
        if (quest == null) {
            return;
        }
        var lines = new ArrayList<FormattedCharSequence>();
        int width = WIDTH - LIST_WIDTH - 30;
        var steps = ClientStory.quest(quest).orElseThrow().steps();
        int done = stepsDone(quest);
        for (int i = 0; i < Math.min(steps.size(), done + 1); i++) {
            if (!lines.isEmpty()) {
                lines.add(FormattedCharSequence.EMPTY);
            }
            lines.addAll(font.split(Component.translatable(Quest.stepKey(quest, steps.get(i))).withColor((i < done ? ClassicUi.GAIN
                    : ClassicUi.CYAN) & 0xFFFFFF), width));
            if (i == done) {
                break;
            }
            var step = steps.get(i);
            for (int k = 0; k < step.intro().size(); k++) {
                spoken(lines, step.intro().get(k), Quest.introKey(quest, step, k), width);
            }
            for (int k = 0; k < step.lines().size(); k++) {
                spoken(lines, step.lines().get(k), Quest.lineKey(quest, step, k), width);
            }
        }
        text = lines;
    }

    private void spoken(List<FormattedCharSequence> lines, Identifier speaker, String key, int width) {
        lines.addAll(font.split(Component.translatable(Quest.speakerKey(speaker)).withColor(ClassicUi.GOLD & 0xFFFFFF).append(": ")
                .append(Component.translatable(key).withColor(ClassicUi.TEXT & 0xFFFFFF)), width));
    }

    // People

    /** Everyone who has spoken or been met, in that order. */
    private static List<Identifier> people() {
        Set<Identifier> met = new LinkedHashSet<>();
        for (var id : quests()) {
            var steps = ClientStory.quest(id).orElseThrow().steps();
            for (int i = 0; i < Math.min(steps.size(), stepsDone(id)); i++) {
                steps.get(i).npc().ifPresent(met::add);
                met.addAll(steps.get(i).intro());
                met.addAll(steps.get(i).lines());
            }
        }
        // Only people with something written about them: not "You", and not the Nimbus, which is an object to use.
        met.removeIf(id -> !net.minecraft.client.resources.language.I18n.exists(Quest.speakerKey(id) + ".about"));
        return List.copyOf(met);
    }

    private void buildPeople() {
        var all = people();
        if (person == null || !all.contains(person)) {
            person = all.isEmpty() ? null : all.getFirst();
        }
        list(all, id -> Component.translatable(Quest.speakerKey(id)), person, id -> person = id);
        if (person != null) {
            text = font.split(Component.translatable(Quest.speakerKey(person) + ".about"), WIDTH - LIST_WIDTH - 24);
        }
    }

    private static @Nullable EntityType<? extends LivingEntity> face(Identifier id) {
        if (FACES.isEmpty()) {
            ModEntities.CHARACTERS.forEach((kind, type) -> FACES.put(kind.id(), type.get()));
            FACES.put("bulma", ModEntities.BULMA.get());
            FACES.put("goku", ModEntities.CHILD_GOKU.get());
            FACES.put("bear_thief", ModEntities.BEAR_THIEF.get());
            FACES.put("grandma", ModEntities.GRANDMA.get());
            FACES.put("turtle", ModEntities.TURTLE.get());
        }
        return id.getNamespace().equals(DragonBlockSuper.MODID) ? FACES.get(id.getPath()) : null;
    }

    private void drawPerson(GuiGraphicsExtractor g, float partialTick) {
        int x = left + LIST_WIDTH + 14;
        int w = WIDTH - LIST_WIDTH - 21;
        int y = top + CONTENT_Y;
        int h = 96;
        ClassicUi.inset(g, x, y, w, h);
        var type = face(person);
        var model = models.computeIfAbsent(person, id -> type == null ? null : type.create(minecraft.level, EntitySpawnReason.LOAD));
        if (model != null) {
            model.tickCount = (int) (Util.getMillis() / 50);
            var state = minecraft.getEntityRenderDispatcher().extractEntity(model, partialTick);
            state.nameTag = null;
            state.shadowPieces.clear();
            float tall = Math.max(0.8F, model.getBbHeight());
            // Room for hair and ears, which reach past the hitbox.
            float room = tall + Math.min(0.45F, tall * 0.3F);
            float scale = Math.min((h - 8) / room, 52);
            float turn = Mth.sin(Util.getMillis() / 1800.0F) * 0.6F;
            g.entity(state, scale, new Vector3f(0, room / 2, 0),
                    new Quaternionf().rotationXYZ((float) Math.PI, turn, 0), null, x + 1, y + 1, x + w - 1, y + h - 1);
        }
        ClassicUi.text(g, font, Component.translatable(Quest.speakerKey(person)), x + 2, y + h + 5, w - 4, ClassicUi.GOLD);
        for (int i = 0; i < Math.min(5, text.size()); i++) {
            g.text(font, text.get(i), x + 2, y + h + 16 + i * 9, ClassicUi.TEXT);
        }
    }

    // Map

    private List<Identifier> places() {
        var places = Journey.of(minecraft.player).places();
        return places.keySet().stream().sorted(java.util.Comparator.comparingDouble(
                id -> places.get(id).distToCenterSqr(minecraft.player.position()))).toList();
    }

    private void buildMap() {
        list(places(), id -> Component.translatable(Places.nameKey(id)), ClientStory.tracked(), id ->
                ClientStory.track(id.equals(ClientStory.tracked()) ? null : id));
    }

    private int mapX() {
        return left + WIDTH - MAP_WIDTH - 1;
    }

    private void drawMap(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int x = mapX() - 6;
        int y = top + CONTENT_Y;
        int h = contentHeight() - 12;
        int w = MAP_WIDTH;
        ClassicUi.inset(g, x, y, w, h);
        var player = minecraft.player;
        var known = Journey.of(player).places();
        double west = player.getX();
        double east = west;
        double north = player.getZ();
        double south = north;
        for (var at : known.values()) {
            west = Math.min(west, at.getX());
            east = Math.max(east, at.getX());
            north = Math.min(north, at.getZ());
            south = Math.max(south, at.getZ());
        }
        // Blocks for one unit on screen, with room for the names at the edge.
        double scale = Math.max(1, Math.max((east - west) / (w - 44), (south - north) / (h - 34)));
        double middleX = (west + east) / 2;
        double middleZ = (north + south) / 2;
        int grid = 64;
        while (grid / scale < 24) {
            grid *= 2;
        }
        g.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
        for (int line = Mth.floor((middleX - w / 2.0 * scale) / grid); line <= (middleX + w / 2.0 * scale) / grid; line++) {
            int at = x + w / 2 + (int) Math.round((line * (double) grid - middleX) / scale);
            g.fill(at, y + 1, at + 1, y + h - 1, 0xFF14203A);
        }
        for (int line = Mth.floor((middleZ - h / 2.0 * scale) / grid); line <= (middleZ + h / 2.0 * scale) / grid; line++) {
            int at = y + h / 2 + (int) Math.round((line * (double) grid - middleZ) / scale);
            g.fill(x + 1, at, x + w - 1, at + 1, 0xFF14203A);
        }
        var taken = new ArrayList<int[]>();
        Identifier under = null;
        for (var id : places()) {
            var at = known.get(id);
            int px = x + w / 2 + (int) Math.round((at.getX() - middleX) / scale);
            int py = y + h / 2 + (int) Math.round((at.getZ() - middleZ) / scale);
            boolean tracked = id.equals(ClientStory.tracked());
            int color = tracked ? ClassicUi.CYAN : ClassicUi.GOLD;
            g.fill(px - 3, py - 3, px + 4, py + 4, ClassicUi.OUTLINE);
            g.fill(px - 2, py - 2, px + 3, py + 3, color);
            if (tracked) {
                g.outline(px - 5, py - 5, 11, 11, ClassicUi.CYAN);
            }
            if (ClassicUi.contains(mouseX, mouseY, px - 5, py - 5, 11, 11)) {
                under = id;
            }
            var name = Component.translatable(Places.nameKey(id));
            int half = font.width(name) / 2;
            int nameX = Math.clamp(px, x + 3 + half, Math.max(x + 3 + half, x + w - 3 - half));
            int nameY = py + 6 > y + h - 11 ? py - 14 : py + 6;
            int[] box = {nameX - half, nameY, nameX + half, nameY + 9};
            // Names that would cover each other wait for the mouse.
            if (taken.stream().noneMatch(other -> box[0] < other[2] && other[0] < box[2] && box[1] < other[3] && other[1] < box[3])) {
                taken.add(box);
                ClassicUi.centered(g, font, name, nameX, nameY, w, tracked ? ClassicUi.CYAN : ClassicUi.TEXT);
            }
        }
        g.pose().pushMatrix();
        g.pose().translate(x + w / 2 + (float) ((player.getX() - middleX) / scale) + 0.5F,
                y + h / 2 + (float) ((player.getZ() - middleZ) / scale) + 0.5F);
        g.pose().rotate((player.getViewYRot(partialTick) + 180) * Mth.DEG_TO_RAD);
        g.pose().translate(-3.5F, -3.5F);
        PixelIcon.ARROW.draw(g, 0, 0, 0xFFFF6A5A);
        g.pose().popMatrix();
        g.disableScissor();
        ClassicUi.text(g, font, Component.translatable(KEY + "north"), x + 5, y + 4, 20, ClassicUi.MUTED);
        ClassicUi.right(g, font, Component.translatable(KEY + "grid", grid), x + w - 5, y + 4, ClassicUi.MUTED);
        ClassicUi.centered(g, font, Component.translatable(KEY + (known.isEmpty() ? "no_places" : "map_help")), x + w / 2,
                y + h + 3, w, ClassicUi.MUTED);
        if (under != null) {
            var at = known.get(under);
            g.setTooltipForNextFrame(font, Component.translatable(Places.nameKey(under)).append(" ")
                    .append(Component.translatable("hud.dragonblocksuper.story.distance",
                            Math.round(Math.sqrt(player.distanceToSqr(at.getX(), player.getY(), at.getZ()))))), mouseX, mouseY);
        }
        hovered = under;
    }

    private @Nullable Identifier hovered;

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (page == Page.MAP && hovered != null && event.button() == 0) {
            ClientStory.track(hovered.equals(ClientStory.tracked()) ? null : hovered);
            rebuildWidgets();
            return true;
        }
        return false;
    }

    // Fights

    private void buildFights() {
        var player = minecraft.player;
        var current = Challenges.current(player).orElse(null);
        var all = Challenges.all();
        int rows = contentHeight() / 20;
        listScroll = Math.clamp(listScroll, 0, Math.max(0, all.size() - rows));
        for (int i = 0; i < Math.min(rows, all.size() - listScroll); i++) {
            var challenge = all.get(i + listScroll);
            boolean on = challenge == current;
            var button = new ClassicButton(left + WIDTH - 65, top + CONTENT_Y + i * 20 + 2, 56, 15,
                    Component.translatable(KEY + (on ? "cancel" : switch (challenge.kind()) {
                        case FIGHT -> "fight";
                        case SPAR -> "spar";
                        case CHORE -> "work";
                    })),
                    on ? ClassicButton.Style.NORMAL : ClassicButton.Style.PRIMARY, pressed -> {
                        ClientPacketDistributor.sendToServer(JournalPayload.challenge(challenge.encounter()));
                        if (!on) {
                            minecraft.setScreen(null);
                        }
                    });
            button.setLocked(!challenge.isOpen(player));
            addRenderableWidget(button);
        }
        shownChallenge = current;
    }

    private Challenges.@Nullable Challenge shownChallenge;

    private void drawFights(GuiGraphicsExtractor g) {
        var player = minecraft.player;
        var journey = Journey.of(player);
        var all = Challenges.all();
        int rows = contentHeight() / 20;
        for (int i = 0; i < Math.min(rows, all.size() - listScroll); i++) {
            var challenge = all.get(i + listScroll);
            int y = top + CONTENT_Y + i * 20;
            boolean open = challenge.isOpen(player);
            boolean on = challenge == shownChallenge;
            g.fill(left + 7, y, left + WIDTH - 7, y + 19, ClassicUi.ROW);
            g.fill(left + 7, y, left + 9, y + 19, on ? ClassicUi.CYAN : open ? ClassicUi.GOLD : ClassicUi.DISABLED);
            (!open ? PixelIcon.LOCK : switch (challenge.kind()) {
                case FIGHT -> PixelIcon.FLAME;
                case SPAR -> PixelIcon.FIGHTER;
                case CHORE -> PixelIcon.HOE;
            }).draw(g, left + 13, y + 6,
                    open ? ClassicUi.GOLD : ClassicUi.DISABLED);
            ClassicUi.text(g, font, Component.translatable(challenge.nameKey()), left + 25, y + 1, WIDTH - 96,
                    open ? ClassicUi.TEXT : ClassicUi.DISABLED);
            Component below;
            int color = ClassicUi.MUTED;
            if (!open) {
                below = Component.translatable(KEY + "locked", Component.translatable(Quest.titleKey(challenge.quest())));
                color = ClassicUi.DISABLED;
            } else {
                int reward = Challenges.reward(player, challenge);
                var paid = reward > 0 ? Component.translatable(KEY + "reward", reward) : Component.translatable(KEY + "paid");
                Integer best = journey.best().get(challenge.encounter());
                below = best == null ? paid : Component.translatable(KEY + "record", paid, Challenges.time(best),
                        journey.wins().getOrDefault(challenge.encounter(), 0));
            }
            ClassicUi.text(g, font, below, left + 25, y + 10, WIDTH - 96, color);
        }
    }

    // Mind

    private static final int MIND_TOP = CONTENT_Y + 24;

    private List<Identifier> opponents() {
        return ImageTraining.opponents();
    }

    private void buildMind() {
        var player = minecraft.player;
        var all = opponents();
        int rows = (contentHeight() - 24) / 20;
        listScroll = Math.clamp(listScroll, 0, Math.max(0, all.size() - rows));
        boolean inside = ImageTraining.isIn(player);
        if (inside) {
            addRenderableWidget(new ClassicButton(left + WIDTH - 73, top + CONTENT_Y + 2, 64, 15, Component.translatable(KEY + "wake"),
                    ClassicButton.Style.PRIMARY, pressed -> sit(ImageTraining.SHADOW)));
        }
        for (int i = 0; i < Math.min(rows, all.size() - listScroll); i++) {
            var opponent = all.get(i + listScroll);
            var button = new ClassicButton(left + WIDTH - 73, top + MIND_TOP + i * 20 + 2, 64, 15,
                    Component.translatable(KEY + "meditate"), ClassicButton.Style.PRIMARY, pressed -> sit(opponent));
            button.setLocked(inside || !ImageTraining.isOpen(player, opponent));
            addRenderableWidget(button);
        }
    }

    private void sit(Identifier opponent) {
        ClientPacketDistributor.sendToServer(JournalPayload.image(opponent));
        minecraft.setScreen(null);
    }

    private void drawMind(GuiGraphicsExtractor g) {
        var player = minecraft.player;
        boolean learned = Abilities.has(player, Abilities.IMAGE_TRAINING);
        boolean inside = ImageTraining.isIn(player);
        var help = font.split(Component.translatable(KEY + (inside ? "mind_inside" : learned ? "mind_help" : "mind_locked")), WIDTH - (inside ? 92 : 20));
        for (int i = 0; i < Math.min(2, help.size()); i++) {
            g.text(font, help.get(i), left + 9, top + CONTENT_Y + 2 + i * 9, ClassicUi.MUTED);
        }
        var all = opponents();
        int rows = (contentHeight() - 24) / 20;
        for (int i = 0; i < Math.min(rows, all.size() - listScroll); i++) {
            var opponent = all.get(i + listScroll);
            int y = top + MIND_TOP + i * 20;
            boolean open = ImageTraining.isOpen(player, opponent);
            int color = open ? ClassicUi.GOLD : ClassicUi.DISABLED;
            g.fill(left + 7, y, left + WIDTH - 7, y + 19, ClassicUi.ROW);
            g.fill(left + 7, y, left + 9, y + 19, color);
            (open ? PixelIcon.MEDITATE : PixelIcon.LOCK).draw(g, left + 13, y + 6, color);
            ClassicUi.text(g, font, Component.translatable(KEY + "mind_level", ImageTraining.name(opponent),
                    ImageTraining.level(player, opponent) + 1), left + 25, y + 1, WIDTH - 104, open ? ClassicUi.TEXT : ClassicUi.DISABLED);
            int reward = ImageTraining.reward(player, opponent);
            Component below = open ? reward > 0 ? Component.translatable(KEY + "reward", reward) : Component.translatable(KEY + "paid")
                    : Challenges.find(opponent).filter(found -> learned).map(found -> Component.translatable(KEY + "locked",
                            Component.translatable(Quest.titleKey(found.quest())))).orElse(Component.translatable(KEY + "mind_needs"));
            ClassicUi.text(g, font, below, left + 25, y + 10, WIDTH - 104, open ? ClassicUi.MUTED : ClassicUi.DISABLED);
        }
    }

    // Everything

    @Override
    public void tick() {
        // The server answers a moment later, and the story goes on behind the screen.
        if (page == Page.FIGHTS && Challenges.current(minecraft.player).orElse(null) != shownChallenge) {
            rebuildWidgets();
        }
    }

    private int visibleLines() {
        return (contentHeight() - 8) / 9;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int way = (int) -Math.signum(scrollY);
        if (page == Page.STORY && mouseX > left + LIST_WIDTH + 10) {
            textScroll = Math.clamp(textScroll + way * 3, 0, Math.max(0, text.size() - visibleLines()));
        } else {
            listScroll += way;
            rebuildWidgets();
        }
        return true;
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (page == Page.STORY && (event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_DOWN
                || event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_UP)) {
            int way = event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_DOWN ? 1 : -1;
            textScroll = Math.clamp(textScroll + way * (visibleLines() - 1), 0, Math.max(0, text.size() - visibleLines()));
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        ClassicUi.panel(g, left, top, WIDTH, HEIGHT);
        ClassicUi.header(g, left, top, WIDTH);
        // Rows are drawn before the buttons on them.
        if (page == Page.FIGHTS) {
            drawFights(g);
        } else if (page == Page.MIND) {
            drawMind(g);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        ClassicUi.text(g, font, title, left + 8, top + 7, WIDTH - 76, ClassicUi.TEXT);
        switch (page) {
            case STORY -> drawStory(g);
            case PEOPLE -> {
                if (person == null) {
                    empty(g, "nobody");
                } else {
                    drawPerson(g, partialTick);
                }
            }
            case MAP -> drawMap(g, mouseX, mouseY, partialTick);
            case FIGHTS, MIND -> { }
        }
    }

    private void drawStory(GuiGraphicsExtractor g) {
        if (quest == null) {
            empty(g, "no_story");
            return;
        }
        int x = left + LIST_WIDTH + 14;
        int w = WIDTH - LIST_WIDTH - 21;
        ClassicUi.inset(g, x, top + CONTENT_Y, w, contentHeight());
        int lines = visibleLines();
        for (int i = 0; i < Math.min(lines, text.size() - textScroll); i++) {
            g.text(font, text.get(i + textScroll), x + 5, top + CONTENT_Y + 5 + i * 9, ClassicUi.TEXT);
        }
        if (text.size() > lines) {
            int track = contentHeight() - 4;
            int size = Math.max(10, track * lines / text.size());
            int at = (track - size) * textScroll / (text.size() - lines);
            g.fill(x + w - 4, top + CONTENT_Y + 2, x + w - 2, top + CONTENT_Y + 2 + track, ClassicUi.ROW);
            g.fill(x + w - 4, top + CONTENT_Y + 2 + at, x + w - 2, top + CONTENT_Y + 2 + at + size, ClassicUi.FRAME_LIGHT);
        }
    }

    private void empty(GuiGraphicsExtractor g, String what) {
        ClassicUi.centered(g, font, Component.translatable(KEY + what), left + WIDTH / 2, top + HEIGHT / 2, WIDTH - 20,
                ClassicUi.MUTED);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
