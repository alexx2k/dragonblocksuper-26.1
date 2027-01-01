package com.alex2k.dragonblocksuper.client.party;

import com.alex2k.dragonblocksuper.ServerConfig;
import com.alex2k.dragonblocksuper.client.gui.ClassicButton;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.network.PartyActionPayload;
import com.alex2k.dragonblocksuper.network.PartyActionPayload.Action;
import com.alex2k.dragonblocksuper.network.PartyPayload;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** The party and everyone else on the server: invite, duel, leave. Opened from the profile. */
public final class PartyScreen extends Screen {
    private static final String KEY = "screen.dragonblocksuper.party.";
    private static final int PANEL_WIDTH = 288;
    private static final int PANEL_HEIGHT = 224;
    private static final int ROWS_Y = 56;
    private static final int ROW = 23;
    private static final int ROWS = 6;

    /** One line of the list. {@code member} is null for someone outside the party. */
    private record Line(UUID id, String name, PartyPayload.Member member) {
    }

    private final Screen parent;
    private List<Line> lines = List.of();
    private PartyPayload shown = PartyPayload.NONE;
    private int first;
    private int left;
    private int top;

    public PartyScreen(Screen parent) {
        super(Component.translatable(KEY + "title"));
        this.parent = parent;
    }

    private List<Line> gather() {
        var found = new ArrayList<Line>();
        var me = minecraft.player.getUUID();
        ClientParty.party().members().stream().filter(member -> !member.id().equals(me))
                .forEach(member -> found.add(new Line(member.id(), member.name(), member)));
        minecraft.getConnection().getOnlinePlayers().stream().map(info -> info.getProfile())
                .filter(profile -> !profile.id().equals(me) && !ClientParty.isMember(profile.id()))
                .sorted(Comparator.comparing(profile -> profile.name(), String.CASE_INSENSITIVE_ORDER))
                .forEach(profile -> found.add(new Line(profile.id(), profile.name(), null)));
        return found;
    }

    private boolean leads() {
        var members = ClientParty.party().members();
        return members.isEmpty() || members.getFirst().id().equals(minecraft.player.getUUID());
    }

    @Override
    protected void init() {
        left = (width - PANEL_WIDTH) / 2;
        top = (height - PANEL_HEIGHT) / 2;
        shown = ClientParty.party();
        lines = gather();
        first = Math.clamp(first, 0, Math.max(0, lines.size() - ROWS));
        for (int i = first; i < Math.min(lines.size(), first + ROWS); i++) {
            var line = lines.get(i);
            int y = top + ROWS_Y + (i - first) * ROW + 2;
            if (line.member() == null) {
                var invite = button(left + 148, y, 64, "invite", Action.INVITE, line.id());
                invite.setLocked(!leads() || shown.members().size() >= ServerConfig.PARTY_SIZE.get());
            } else if (leads()) {
                button(left + 148, y, 64, "dismiss", Action.DISMISS, line.id());
            }
            if (ServerConfig.DUELS.get() && (line.member() == null || line.member().isHere())) {
                button(left + 216, y, 64, "duel", Action.CHALLENGE, line.id())
                        .setTooltip(Tooltip.create(Component.translatable(KEY + "duel.tooltip")));
            }
        }
        // A question takes the place of the explanation at the top.
        boolean duel = shown.challenger().isPresent();
        if (duel || shown.invitedBy().isPresent()) {
            button(left + 164, top + 28, 56, "accept", duel ? Action.FIGHT : Action.JOIN, null);
            button(left + 224, top + 28, 56, "decline", duel ? Action.REFUSE : Action.DECLINE, null);
        }
        if (!shown.members().isEmpty()) {
            button(left + 8, top + PANEL_HEIGHT - 24, 100, "leave", Action.LEAVE, null);
        }
        addRenderableWidget(new ClassicButton(left + PANEL_WIDTH - 108, top + PANEL_HEIGHT - 24, 100, 18,
                Component.translatable("gui.done"), ClassicButton.Style.PRIMARY, pressed -> onClose()));
    }

    private ClassicButton button(int x, int y, int width, String text, Action action, UUID about) {
        return addRenderableWidget(new ClassicButton(x, y, width, 17, Component.translatable(KEY + text),
                ClassicButton.Style.NORMAL, pressed -> ClientPacketDistributor.sendToServer(
                        about == null ? new PartyActionPayload(action) : new PartyActionPayload(action, about))));
    }

    @Override
    public void tick() {
        if (minecraft.player == null || minecraft.getConnection() == null) {
            return;
        }
        if (!shown.equals(ClientParty.party()) || !lines.equals(gather())) {
            rebuildWidgets();
        }
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        int before = first;
        first = Math.clamp(first - (int) Math.signum(scrollY), 0, Math.max(0, lines.size() - ROWS));
        if (first != before) {
            rebuildWidgets();
        }
        return true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        g.fill(0, 0, width, height, ClassicUi.DIM);
        ClassicUi.panel(g, left, top, PANEL_WIDTH, PANEL_HEIGHT);
        ClassicUi.header(g, left, top, PANEL_WIDTH);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        ClassicUi.text(g, font, title, left + 8, top + 7, PANEL_WIDTH - 80, ClassicUi.TEXT);
        if (!shown.members().isEmpty()) {
            ClassicUi.right(g, font, Component.translatable(KEY + "size", shown.members().size(), ServerConfig.PARTY_SIZE.get()),
                    left + PANEL_WIDTH - 8, top + 7, ClassicUi.GOLD);
        }
        boolean asked = shown.challenger().isPresent() || shown.invitedBy().isPresent();
        var text = shown.challenger().map(name -> Component.translatable(KEY + "challenged", name))
                .or(() -> shown.invitedBy().map(name -> Component.translatable(KEY + "invited", name)))
                .orElseGet(() -> Component.translatable(KEY + "about"));
        var words = font.split(text, asked ? 148 : PANEL_WIDTH - 16);
        for (int i = 0; i < Math.min(3, words.size()); i++) {
            g.text(font, words.get(i), left + 8, top + 26 + i * 9, asked ? ClassicUi.GOLD : ClassicUi.CYAN);
        }
        for (int i = first; i < Math.min(lines.size(), first + ROWS); i++) {
            drawLine(g, lines.get(i), top + ROWS_Y + (i - first) * ROW);
        }
        if (lines.isEmpty()) {
            ClassicUi.centered(g, font, Component.translatable(KEY + "nobody"), left + PANEL_WIDTH / 2, top + 100,
                    PANEL_WIDTH - 16, ClassicUi.MUTED);
        }
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    private void drawLine(GuiGraphicsExtractor g, Line line, int y) {
        var member = line.member();
        g.fill(left + 6, y, left + PANEL_WIDTH - 6, y + ROW - 2, ClassicUi.ROW);
        g.fill(left + 6, y, left + 8, y + ROW - 2, member != null ? ClassicUi.GOLD : ClassicUi.FRAME);
        boolean here = member == null || member.isHere();
        ClassicUi.text(g, font, Component.literal(line.name()), left + 12, y + (member == null ? 7 : 2), 132,
                here ? ClassicUi.TEXT : ClassicUi.DISABLED);
        if (member != null) {
            var state = !here ? Component.translatable(KEY + "away")
                    : Component.translatable(KEY + "state", member.level(), Integer.bitCount(member.balls()));
            ClassicUi.text(g, font, state, left + 12, y + 12, 132, ClassicUi.MUTED);
        }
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
