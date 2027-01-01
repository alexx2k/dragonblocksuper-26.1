package com.alex2k.dragonblocksuper.client.ki;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.aura.AuraMesh;
import com.alex2k.dragonblocksuper.client.aura.AuraPainter;
import com.alex2k.dragonblocksuper.client.form.AwakeningScene;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.joml.Vector3f;

/** Light round a fighter who reaches a new form: drawn in, then let go as a shockwave and a pillar to the sky. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class AwakeningEffects {
    private static final float WAVE_TICKS = 24;
    private static final float PILLAR_TICKS = 34;
    private static final float PILLAR_HEIGHT = 48;

    private AwakeningEffects() {
    }

    @SubscribeEvent
    public static void submit(SubmitCustomGeometryEvent event) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var camera = event.getLevelRenderState().cameraRenderState;
        for (Player player : minecraft.level.players()) {
            var scene = AwakeningScene.scene(player);
            var form = AwakeningScene.form(player);
            if (scene == null || form == null || player.isInvisible() || player.isSpectator()) {
                continue;
            }
            float time = AwakeningScene.time(player, partialTick);
            float since = time - scene.burst();
            int color = form.auraColor();
            int pale = AuraMesh.lighten(color, 0.7F);
            float clock = AuraPainter.seconds();
            Vec3 at = player.getPosition(partialTick).subtract(camera.pos);
            var pose = event.getPoseStack();
            var collector = event.getSubmitNodeCollector();
            pose.pushPose();
            pose.translate(at.x, at.y, at.z);
            if (since < 0) {
                float gathered = CastFrame.ease((time - scene.cry() + 40) / 30)
                        * (scene.grows() ? 1 - CastFrame.ease((time - scene.cry()) / 5) : 1);
                if (gathered > 0) {
                    pose.translate(0, 1, 0);
                    KiPlane.facing(pose, collector, camera.orientation, sink -> new KiFlames(sink)
                            .gather(0, 0, 3.2F, 0.4F, pale, gathered * 0.9F, clock * 1.4F, player.getId()));
                }
            } else {
                float wave = since / WAVE_TICKS;
                if (wave < 1) {
                    float radius = (scene.thunder() ? 6 : 5) * (1 - (1 - wave) * (1 - wave));
                    float fade = 1 - wave * wave;
                    collector.order(KiPlane.ORDER).submitCustomGeometry(pose, KiPlane.FLAMES, (matrix, buffer) ->
                            GroundFlames.draw((x, y, z, argb) -> buffer.addVertex(matrix, x, y + 0.05F, z).setColor(argb),
                                    Math.max(0.2F, radius), 1.5F, color, fade, clock, player.getId()));
                }
                float left = 1 - since / PILLAR_TICKS;
                if (left > 0) {
                    // Behind the fighter, so they stand out against it.
                    Vec3 back = new Vec3(at.x, 0, at.z).normalize().scale(0.7);
                    pose.translate(back.x, 0, back.z);
                    float wide = (0.5F + 1.5F * Math.min(1, since / 3)) * left * (1 + 0.05F * Mth.sin(clock * 30));
                    KiPlane.on(pose, collector, new Vector3f(1, 0, 0).rotate(camera.orientation), new Vector3f(0, 1, 0),
                            sink -> {
                                pillar(sink, wide * 1.9F, color, left * 0.45F);
                                pillar(sink, wide, pale, left * 0.85F);
                            });
                }
            }
            pose.popPose();
        }
    }

    /** Solid in the middle, fading to both sides and to the top. */
    private static void pillar(AuraMesh.Sink sink, float half, int color, float alpha) {
        int solid = Math.round(Mth.clamp(alpha, 0, 1) * 255) << 24 | color & 0xFFFFFF;
        int clear = color & 0xFFFFFF;
        for (int side = -1; side <= 1; side += 2) {
            sink.vertex(0, 0, 0, solid);
            sink.vertex(0, PILLAR_HEIGHT, 0, clear);
            sink.vertex(side * half, PILLAR_HEIGHT, 0, clear);
            sink.vertex(side * half, 0, 0, clear);
        }
    }
}
