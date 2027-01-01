package com.alex2k.dragonblocksuper.client.mind;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.ki.ArmFrame;
import com.alex2k.dragonblocksuper.story.encounter.ImageTraining;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Sitting down to train in one's head: the pose everyone sees, and the eyes closing of whoever does it. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class Meditation {
    static final int DARK = 0x07060F;
    private static final int FADE_TICKS = 16;
    private static final int OPEN_TICKS = 24;
    /** How far the hips come down, in blocks. */
    private static final float DOWN = 0.62F;
    private static final Map<Player, Sit> SITS = new WeakHashMap<>();
    private static float dark;
    private static float lastFrame;

    private static final class Sit {
        private float amount;
        private float last;

        private float advance(Player player, float now) {
            float step = Mth.clamp(now - last, 0, 5);
            last = now;
            amount = Mth.clamp(amount + (ImageTraining.isSitting(player) ? step : -step) / 9, 0, 1);
            return amount * amount * (3 - 2 * amount);
        }
    }

    private record Frame(float amount, float time) implements ArmFrame {
        @Override
        public Hands hands() {
            float breath = Mth.sin(time * 0.08F) * 0.18F;
            return new Hands(new Vector3f(-1.5F, 8.3F + breath, -4.8F), new Vector3f(1.5F, 8.3F + breath, -4.8F),
                    new Vector3f(-1, 0.7F, 0.5F), new Vector3f(1, 0.7F, 0.5F), 0);
        }

        @Override
        public Stance stance() {
            return new Stance(0.28F, 0, 1);
        }
    }

    private Meditation() {
    }

    public static @Nullable ArmFrame frame(Player player, AvatarRenderState state) {
        float now = player.tickCount + state.partialTick;
        float amount = SITS.computeIfAbsent(player, ignored -> new Sit()).advance(player, now);
        if (amount <= 0) {
            return null;
        }
        state.y -= DOWN * player.getScale() * amount;
        return new Frame(amount, now);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void renderHand(RenderHandEvent event) {
        var player = Minecraft.getInstance().player;
        if (player != null && ImageTraining.isSitting(player)) {
            event.setCanceled(true);
        }
    }

    /** Shut at once, to open slowly from there. */
    static void close() {
        dark = 1;
    }

    private static float sitting;

    /** Eyes close at the end of sitting down, and open again wherever the mind is then. */
    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        var player = Minecraft.getInstance().player;
        if (player == null) {
            dark = 0;
            return;
        }
        float now = player.tickCount + deltaTracker.getGameTimeDeltaPartialTick(false);
        float step = now < lastFrame ? 0 : Math.min(now - lastFrame, 3);
        lastFrame = now;
        boolean sits = ImageTraining.isSitting(player);
        sitting = sits ? sitting + step : 0;
        if (sits && sitting > ImageTraining.SIT_TICKS - FADE_TICKS - 4) {
            dark = Math.min(1, dark + step / FADE_TICKS);
        } else {
            dark = Math.max(0, dark - step / OPEN_TICKS);
        }
        if (dark > 0) {
            // Like lids: from above and below, meeting a little under the middle.
            int alpha = Math.round(255 * Math.min(1, dark * 1.3F)) << 24;
            int width = g.guiWidth();
            int height = g.guiHeight();
            int upper = Math.round(height * 0.55F * dark);
            int lower = Math.round(height * 0.45F * dark);
            g.fillGradient(0, 0, width, upper, alpha | DARK, alpha | DARK);
            g.fillGradient(0, height - lower, width, height, alpha | DARK, alpha | DARK);
            g.fillGradient(0, upper, width, height - lower, alpha / 2 & 0xFF000000 | DARK, alpha / 2 & 0xFF000000 | DARK);
        }
    }
}
