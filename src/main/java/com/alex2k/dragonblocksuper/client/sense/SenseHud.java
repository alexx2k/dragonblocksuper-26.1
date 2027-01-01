package com.alex2k.dragonblocksuper.client.sense;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.client.gui.PixelIcon;
import com.alex2k.dragonblocksuper.network.SensePayload;
import com.alex2k.dragonblocksuper.network.SensedPayload;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.ability.SkillLevels;
import com.alex2k.dragonblocksuper.player.sense.KiSense;
import com.alex2k.dragonblocksuper.player.sense.KiSense.Presence;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** What a player feels with their Ki sense: a flame where each presence is, or at the edge of the view towards it. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class SenseHud {
    private static final String KEY = "hud.dragonblocksuper.sense.";
    private static final int[] COLORS = {0xFF8FA6C8, 0xFF7BD3FF, 0xFF8CF08C, 0xFFFFB13D, 0xFFFF5A4A};
    private static final int FRIEND = 0xFF55E4FF;
    private static final int FADE_MILLIS = 450;
    /** Words appear only this close to where the player looks, so a crowd stays readable. */
    private static final int WORDS_WITHIN = 46;
    private static final int NUMBER_WIDTH = 26;
    private static final int LINE_WIDTH = 70;
    private static final int NUMBER_HEIGHT = 11;

    private static final class Mark {
        private Presence presence;
        private Vec3 shown;
        private long since;
        private long gone;
        // Where it is on screen in this frame.
        private int x;
        private int y;
        private float turn;
        private boolean outside;
        private float seen;
    }

    private static final Map<Integer, Mark> MARKS = new HashMap<>();
    private static long lastFrame;

    private SenseHud() {
    }

    public static void toggle(LocalPlayer player) {
        boolean on = !KiSense.isOn(player);
        ClientPacketDistributor.sendToServer(new SensePayload(on));
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(
                on ? ModSounds.KI_CHARGE_START.get() : ModSounds.AURA_END.get(), 1.5F, 0.3F));
    }

    public static void receive(SensedPayload payload) {
        long now = Util.getMillis();
        MARKS.values().forEach(mark -> mark.gone = mark.gone == 0 ? now : mark.gone);
        for (var presence : payload.around()) {
            var mark = MARKS.computeIfAbsent(presence.entity(), id -> {
                var created = new Mark();
                created.since = now;
                created.shown = presence.position();
                return created;
            });
            mark.presence = presence;
            mark.gone = 0;
        }
    }

    /** How many presences are felt right now. */
    public static int felt() {
        return (int) MARKS.values().stream().filter(mark -> mark.gone == 0).count();
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        var player = Minecraft.getInstance().player;
        long now = Util.getMillis();
        if (player == null || !KiSense.isOn(player)) {
            MARKS.values().forEach(mark -> mark.gone = mark.gone == 0 ? now : mark.gone);
        }
        MARKS.values().removeIf(mark -> mark.gone != 0 && now - mark.gone > FADE_MILLIS);
    }

    @SubscribeEvent
    public static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        MARKS.clear();
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        long now = Util.getMillis();
        float seconds = Math.min(0.1F, (now - lastFrame) / 1000.0F);
        lastFrame = now;
        if (player == null || MARKS.isEmpty() || minecraft.options.hideGui) {
            return;
        }
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        boolean steady = SkillLevels.of(player, Abilities.KI_SENSE) >= KiSense.STEADY_LEVEL;
        Vec3 eyes = minecraft.gameRenderer.getMainCamera().position();
        var marks = new ArrayList<Mark>();
        for (Mark mark : MARKS.values()) {
            // Someone in view is followed smoothly. Others move to where they were last felt.
            var entity = steady ? player.level().getEntity(mark.presence.entity()) : null;
            Vec3 at = entity == null ? mark.presence.position()
                    : entity.getPosition(partialTick).add(0, entity.getBbHeight() / 2, 0);
            mark.shown = entity != null ? at : mark.shown.lerp(at, 1 - Math.exp(-seconds * 5));
            mark.seen = Mth.clamp((now - mark.since) / (float) FADE_MILLIS, 0, 1)
                    * (mark.gone == 0 ? 1 : Mth.clamp(1 - (now - mark.gone) / (float) FADE_MILLIS, 0, 1));
            if (mark.seen > 0.03F) {
                place(g, minecraft, mark);
                marks.add(mark);
            }
        }
        marks.sort(Comparator.comparingDouble((Mark mark) -> mark.shown.distanceToSqr(eyes)).reversed());
        marks.forEach(mark -> draw(g, mark, now, steady));
        words(g, minecraft, marks, eyes, steady);
    }

    private static void place(GuiGraphicsExtractor g, Minecraft minecraft, Mark mark) {
        int width = g.guiWidth();
        int height = g.guiHeight();
        var point = minecraft.gameRenderer.projectPointToScreen(mark.shown);
        boolean behind = point.z > 1;
        float across = (float) point.x * (behind ? -1 : 1);
        float up = (float) point.y * (behind ? -1 : 1);
        // An oval around the middle, clear of the hotbar and the corners.
        float edge = (float) Math.hypot(across / 0.8F, up / 0.62F);
        mark.outside = behind || edge > 1;
        if (mark.outside && edge > 1.0E-4F) {
            across /= edge;
            up /= edge;
        }
        mark.x = Math.round((across + 1) / 2 * width);
        mark.y = Math.round((1 - up) / 2 * height);
        mark.turn = (float) Mth.atan2(across * width, up * height);
    }

    private static int color(Mark mark) {
        return (mark.presence.friend() ? FRIEND : COLORS[mark.presence.feeling().ordinal()]) & 0xFFFFFF;
    }

    private static int halo(Mark mark) {
        return 6 + mark.presence.feeling().ordinal() * 2;
    }

    private static void draw(GuiGraphicsExtractor g, Mark mark, long now, boolean steady) {
        float pulse = 0.5F + 0.5F * Mth.sin(now / 260.0F + mark.presence.entity());
        int alpha = Math.round(255 * mark.seen * (steady ? 0.85F : 0.45F + 0.35F * pulse));
        int tint = alpha << 24 | color(mark);
        if (mark.outside) {
            g.pose().pushMatrix();
            g.pose().translate(mark.x, mark.y);
            g.pose().rotate(mark.turn);
            g.pose().translate(-3.5F, -11);
            PixelIcon.ARROW.draw(g, 0, 0, tint);
            g.pose().popMatrix();
        }
        // A soft halo that grows with how strong they feel.
        int halo = halo(mark) - 1 + Math.round(pulse * 2);
        for (int ring = 3; ring > 0; ring--) {
            disc(g, mark.x, mark.y, halo * ring / 3, Math.round(alpha * 0.16F) << 24 | color(mark));
        }
        PixelIcon.FLAME.draw(g, mark.x - 3, mark.y - 3, tint);
    }

    /** Everything about whoever is nearest to where the player looks, and bare numbers for others where there is room. */
    private static void words(GuiGraphicsExtractor g, Minecraft minecraft, List<Mark> marks, Vec3 eyes, boolean steady) {
        // Level 3 and 4 only feel about how much.
        boolean exact = SkillLevels.of(minecraft.player, Abilities.KI_SENSE) >= KiSense.HIDDEN_LEVEL;
        var written = new ArrayList<Mark>();
        marks.stream().filter(mark -> !mark.outside).sorted(Comparator.comparingDouble(mark -> fromMiddle(g, mark)))
                .forEach(mark -> {
            var presence = mark.presence;
            int tint = Math.round(230 * mark.seen) << 24 | color(mark);
            boolean looked = written.isEmpty() && fromMiddle(g, mark) < WORDS_WITHIN;
            if (!looked && (presence.power() < 0 || written.stream().anyMatch(other ->
                    Math.abs(other.x - mark.x) < (other == written.getFirst() ? LINE_WIDTH : NUMBER_WIDTH) && Math.abs(other.y - mark.y) < NUMBER_HEIGHT * 4))) {
                return;
            }
            written.add(mark);
            int below = mark.y + halo(mark) + 3;
            if (presence.power() >= 0) {
                var number = Component.literal((exact ? "" : "~") + String.format(Locale.ROOT, "%,d", presence.power()));
                ClassicUi.centered(g, minecraft.font, number, mark.x, below, 80, tint);
                below += 10;
            }
            if (looked) {
                var name = presence.name().orElse(Component.translatable(KEY
                        + presence.feeling().name().toLowerCase(Locale.ROOT)));
                ClassicUi.centered(g, minecraft.font, name, mark.x, mark.y - halo(mark) - 11, 110, tint);
                if (steady) {
                    var distance = Component.translatable("hud.dragonblocksuper.story.distance",
                            Math.round(mark.shown.distanceTo(eyes)));
                    var line = presence.health() < 0 ? distance
                            : Component.translatable(KEY + "health", distance, presence.health());
                    ClassicUi.centered(g, minecraft.font, line, mark.x, below, 120,
                            Math.round(230 * mark.seen) << 24 | ClassicUi.MUTED & 0xFFFFFF);
                }
            }
        });
    }

    private static double fromMiddle(GuiGraphicsExtractor g, Mark mark) {
        return Math.hypot(mark.x - g.guiWidth() / 2.0, mark.y - g.guiHeight() / 2.0);
    }

    private static void disc(GuiGraphicsExtractor g, int x, int y, int radius, int color) {
        for (int row = -radius; row <= radius; row++) {
            int half = (int) Math.round(Math.sqrt(radius * radius - row * row));
            g.fill(x - half, y + row, x + half + 1, y + row + 1, color);
        }
    }
}
