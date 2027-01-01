package com.alex2k.dragonblocksuper.client.party;

import com.alex2k.dragonblocksuper.ClientConfig;
import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.network.PartyPayload;
import java.util.UUID;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/** What this client knows of the player's party, and the names and health of its members at the edge of the screen. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class ClientParty {
    private static final int WIDTH = 72;
    private static final int ROW = 18;
    private static PartyPayload party = PartyPayload.NONE;

    private ClientParty() {
    }

    @SubscribeEvent
    public static void payloads(RegisterClientPayloadHandlersEvent event) {
        event.register(PartyPayload.TYPE, (payload, context) -> party = payload);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        party = PartyPayload.NONE;
    }

    public static PartyPayload party() {
        return party;
    }

    static boolean isMember(UUID player) {
        return party.members().stream().anyMatch(member -> member.id().equals(player));
    }

    /** Someone of the party who is not the opponent in a duel. */
    public static boolean isFriend(Entity entity) {
        return isMember(entity.getUUID()) && party.dueling().filter(entity.getUUID()::equals).isEmpty();
    }

    /** Whether there is anyone to play with. Alone, the profile does without the button. */
    public static boolean isUseful() {
        var connection = Minecraft.getInstance().getConnection();
        return !party.members().isEmpty() || connection != null && connection.getOnlinePlayers().size() > 1;
    }

    @SubscribeEvent
    public static void layers(RegisterGuiLayersEvent event) {
        event.registerBelow(VanillaGuiLayers.BOSS_OVERLAY,
                Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "party"), ClientParty::render);
    }

    /** Opposite the quest tracker, so the two never meet. */
    private static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui || party.members().size() < 2
                || minecraft.getDebugOverlay().showDebugScreen()) {
            return;
        }
        boolean left = ClientConfig.TRACKER_SIDE.get() == ClientConfig.Side.RIGHT;
        int x = left ? 4 : g.guiWidth() - 4 - WIDTH;
        // Under status effects, which hang from the top right corner.
        int y = 54;
        for (var member : party.members()) {
            if (member.id().equals(minecraft.player.getUUID()) || y > g.guiHeight() - 90) {
                continue;
            }
            g.fill(x, y, x + WIDTH, y + ROW - 2, 0xB0111B2E);
            ClassicUi.text(g, minecraft.font, Component.literal(member.name()), x + 3, y + 2, WIDTH - 6,
                    member.isHere() ? ClassicUi.TEXT : ClassicUi.DISABLED);
            if (member.isHere()) {
                ClassicUi.bar(g, x + 2, y + 11, WIDTH - 4, 4, member.health() / 100.0F, 0xE0483C);
            }
            y += ROW;
        }
    }
}
