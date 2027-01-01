package com.alex2k.dragonblocksuper.client.story;

import com.alex2k.dragonblocksuper.client.gui.ClassicButton;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.network.DialogueClosedPayload;
import com.alex2k.dragonblocksuper.network.DialoguePayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Speech at the bottom of the screen, one line at a time. The game goes on behind it. Skip, Escape and reading to the
 * end all tell the server the same thing.
 */
public final class DialogueScreen extends Screen {
    private static final String KEY = "screen.dragonblocksuper.dialogue.";
    private static final int MAX_WIDTH = 312;
    static final int HEIGHT = 84;
    private static final int TEXT_Y = 24;
    private static final int BUTTON_Y = 61;
    private static final int MAX_LINES = 4;
    /** So a click meant for a punch does not turn the page. */
    private static final int SHORTEST_READ_MILLIS = 250;

    private final DialoguePayload dialogue;
    private int line;
    private long shownAt;
    private int left;
    private int top;
    private int panelWidth;
    private boolean closed;

    public DialogueScreen(DialoguePayload dialogue) {
        super(Component.translatable(KEY + "title"));
        this.dialogue = dialogue;
        shownAt = Util.getMillis();
    }

    @Override
    protected void init() {
        panelWidth = Math.min(MAX_WIDTH, width - 8);
        left = (width - panelWidth) / 2;
        top = height - HEIGHT - 4;
        boolean last = line == dialogue.lines().size() - 1;
        var next = new ClassicButton(left + panelWidth - 78, top + BUTTON_Y, 72, 18,
                Component.translatable(KEY + (last ? "close" : "next")), ClassicButton.Style.PRIMARY,
                pressed -> advance());
        addRenderableWidget(next);
        if (!last) {
            addRenderableWidget(new ClassicButton(left + 6, top + BUTTON_Y, 60, 18, Component.translatable(KEY + "skip"),
                    ClassicButton.Style.NORMAL, pressed -> onClose()));
        }
        // Enter and Space turn the page from the start.
        setInitialFocus(next);
        SpeakerFocus.on(dialogue.lines().get(line).speaker());
    }

    @Override
    public void tick() {
        SpeakerFocus.tick();
    }

    private void advance() {
        if (Util.getMillis() - shownAt < SHORTEST_READ_MILLIS) {
            return;
        }
        if (line == dialogue.lines().size() - 1) {
            dialogue.lines().forEach(read -> SceneSkip.markSeen(read.text()));
            onClose();
            return;
        }
        line++;
        shownAt = Util.getMillis();
        rebuildWidgets();
        triggerImmediateNarration(true);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() == 0 && ClassicUi.contains(event.x(), event.y(), left, top, panelWidth, HEIGHT)) {
            advance();
            return true;
        }
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        // No dimming or blur: the scene behind is part of the conversation.
        ClassicUi.panel(g, left, top, panelWidth, HEIGHT);
        ClassicUi.header(g, left, top, panelWidth);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        var shown = dialogue.lines().get(line);
        var page = Component.literal(line + 1 + " / " + dialogue.lines().size());
        ClassicUi.text(g, font, Component.translatable(shown.speaker()), left + 8, top + 7,
                panelWidth - 24 - font.width(page), ClassicUi.GOLD);
        ClassicUi.right(g, font, page, left + panelWidth - 8, top + 7, ClassicUi.MUTED);
        var lines = font.split(Component.translatable(shown.text()), panelWidth - 16);
        for (int i = 0; i < Math.min(MAX_LINES, lines.size()); i++) {
            g.text(font, lines.get(i), left + 8, top + TEXT_Y + i * 9, ClassicUi.TEXT);
        }
    }

    @Override
    public Component getNarrationMessage() {
        var shown = dialogue.lines().get(line);
        return CommonComponents.joinForNarration(Component.translatable(shown.speaker()),
                Component.translatable(shown.text()));
    }

    /** However it closes, including being replaced by another screen. */
    @Override
    public void removed() {
        SpeakerFocus.on(null);
        if (!closed) {
            closed = true;
            if (minecraft.getConnection() != null) {
                ClientPacketDistributor.sendToServer(new DialogueClosedPayload(dialogue.dialogue()));
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
