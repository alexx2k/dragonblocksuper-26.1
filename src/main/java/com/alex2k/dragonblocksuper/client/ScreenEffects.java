package com.alex2k.dragonblocksuper.client;

import com.alex2k.dragonblocksuper.ClientConfig;
import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.entity.ki.KiBurstEntity;
import com.alex2k.dragonblocksuper.move.MoveCast;
import com.alex2k.dragonblocksuper.move.MoveCasting;
import com.alex2k.dragonblocksuper.move.MoveStyle;
import com.alex2k.dragonblocksuper.network.FlashPayload;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Shakes the view and lights up the screen. Both can be turned down or off, as they make some people unwell. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class ScreenEffects {
    private static final double SHAKE_RANGE = 36;
    /** Degrees at full strength. */
    private static final float SHAKE_DEGREES = 2.4F;
    private static final int FADE_IN = 2;

    private static float shake;
    private static float lastShake;
    private static boolean transformed;
    private static int flashAge = -1;
    private static int flashTicks;
    private static int flashColor;

    private ScreenEffects() {
    }

    public static void shake(float strength) {
        shake = Math.min(1, Math.max(shake, strength));
    }

    public static void flash(FlashPayload flash) {
        flashAge = 0;
        flashTicks = flash.ticks();
        flashColor = flash.color();
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || minecraft.level == null) {
            shake = lastShake = 0;
            flashAge = -1;
            transformed = false;
            return;
        }
        if (minecraft.isPaused()) {
            return;
        }
        lastShake = shake;
        shake = shake < 0.02F ? 0 : shake * 0.84F;
        for (var burst : minecraft.level.getEntities(EntityTypeTest.forClass(KiBurstEntity.class),
                player.getBoundingBox().inflate(SHAKE_RANGE), burst -> burst.tickCount == 1 && burst.getRadius() >= 2.5F)) {
            float near = 1 - (float) (burst.distanceTo(player) / SHAKE_RANGE);
            shake(Math.min(1, 0.3F + burst.getRadius() / 9) * Math.max(0, near));
        }
        MoveCast cast = MoveCasting.cast(player);
        if (cast.phase() == MoveCast.Phase.RELEASED && cast.style() == MoveStyle.WAVE) {
            shake(0.28F);
        }
        boolean now = PlayerForms.active(player).isPresent();
        if (now && !transformed && player.tickCount > 20) {
            shake(0.8F);
        }
        transformed = now;
        if (flashAge >= 0 && ++flashAge > flashTicks) {
            flashAge = -1;
        }
    }

    @SubscribeEvent
    public static void shakeView(ViewportEvent.ComputeCameraAngles event) {
        float partialTick = (float) event.getPartialTick();
        float now = Mth.lerp(partialTick, lastShake, shake);
        int setting = ClientConfig.SCREEN_SHAKE.get();
        var player = Minecraft.getInstance().player;
        if (now <= 0 || setting == 0 || player == null) {
            return;
        }
        float time = player.tickCount + partialTick;
        float degrees = SHAKE_DEGREES * now * now * setting / 100;
        event.setYaw(event.getYaw() + degrees * Mth.sin(time * 2.9F));
        event.setPitch(event.getPitch() + degrees * 0.8F * Mth.sin(time * 3.7F + 1));
        event.setRoll(event.getRoll() + degrees * 0.6F * Mth.sin(time * 2.3F + 2));
    }

    /** Over the world and under the HUD. */
    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        int setting = ClientConfig.FLASH_STRENGTH.get();
        if (flashAge < 0 || setting == 0) {
            return;
        }
        float age = flashAge + deltaTracker.getGameTimeDeltaPartialTick(false);
        float fade = age < FADE_IN ? age / FADE_IN : 1 - (age - FADE_IN) / Math.max(1, flashTicks - FADE_IN);
        int alpha = Math.round(255 * Mth.clamp(fade * fade, 0, 1) * setting / 100);
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), alpha << 24 | flashColor & 0xFFFFFF);
    }
}
