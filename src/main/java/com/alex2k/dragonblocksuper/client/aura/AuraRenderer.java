package com.alex2k.dragonblocksuper.client.aura;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.flight.FlightClientEvents;
import com.alex2k.dragonblocksuper.client.form.AwakeningScene;
import com.alex2k.dragonblocksuper.player.aura.AuraState;
import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.flight.FlightMode;
import com.alex2k.dragonblocksuper.player.form.PlayerForm;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/**
 * Draws each visible player's aura as a flame shape turned toward the camera. Runs only while the world is drawn, so
 * inventory previews stay clean. In first person your own aura is only hinted at by {@link #renderFirstPerson}.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class AuraRenderer {
    // Refinement used while charging Ki in base form: between a raw and a mastered form.
    static final float BASE_REFINEMENT = 0.55F;
    private static final double MAX_DISTANCE = 96;
    private static final Map<UUID, Visual> VISUALS = new HashMap<>();

    private AuraRenderer() {
    }

    public static void clear() {
        VISUALS.clear();
    }

    /** The HUD layer for your own aura in first person, where the world flames would cover the view. */
    public static void renderFirstPerson(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || minecraft.getCameraEntity() != player || player.isInvisible() || player.isSpectator()
                || !minecraft.options.getCameraType().isFirstPerson()) {
            return;
        }
        Visual visual = VISUALS.get(player.getUUID());
        if (visual != null) {
            AuraPainter.edges(g, visual.color, visual.strength, visual.refinement, visual.surge, visual.time);
        }
    }

    @SubscribeEvent
    public static void submit(SubmitCustomGeometryEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        long now = Util.getMillis();
        for (AbstractClientPlayer player : minecraft.level.players()) {
            AuraState state = player.getExistingData(ModAttachments.AURA).orElse(AuraState.NONE);
            Visual visual = VISUALS.get(player.getUUID());
            boolean wanted = !state.source().equals(AuraState.NO_AURA);
            if (visual == null) {
                if (!wanted) {
                    continue;
                }
                visual = new Visual(now);
                VISUALS.put(player.getUUID(), visual);
            }
            visual.advance(player, state, wanted, now);
            if (!wanted && visual.strength <= 0.01F) {
                VISUALS.remove(player.getUUID());
                continue;
            }

            boolean ownFirstPerson = player == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson();
            if (ownFirstPerson || player.isInvisible() || player.isSpectator()) {
                continue;
            }
            Vec3 position = player.getPosition(partialTick);
            double dx = position.x - camera.x;
            double dz = position.z - camera.z;
            double flat = Math.sqrt(dx * dx + dz * dz);
            if (flat > MAX_DISTANCE || flat < 0.05) {
                continue;
            }
            float awayX = (float) (dx / flat);
            float awayZ = (float) (dz / flat);
            float time = visual.time;
            int seed = player.getId();
            AuraShape shape = AuraShape.at(visual.refinement).surged(visual.surge, visual.time);
            Visual drawn = visual;
            // Sprint flight swings the flames round so they trail behind, on screen, like a comet tail.
            float trail = 0.0F;
            if (FlightClientEvents.mode(player) == FlightMode.SPRINT) {
                Vec3 motion = player.position().subtract(player.xo, player.yo, player.zo);
                motion = motion.lengthSqr() > 1.0E-4 ? motion.normalize() : player.getLookAngle();
                float right = (float) (motion.z * awayX - motion.x * awayZ);
                float up = (float) motion.y;
                float onScreen = Math.min(1.0F, (float) Math.sqrt(right * right + up * up) * 1.5F);
                trail = (float) Math.atan2(right, -up) * onScreen;
            }
            float sin = Mth.sin(trail);
            float cos = Mth.cos(trail);

            var poseStack = event.getPoseStack();
            poseStack.pushPose();
            // Sit the flames a little behind the body so they frame the fighter.
            poseStack.translate(dx + awayX * 0.28, position.y - camera.y, dz + awayZ * 0.28);
            // Position and colour only, so the flames are not shaded like a solid surface.
            event.getSubmitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.debugQuads(),
                    (pose, buffer) -> new AuraMesh((x, y, depth, argb) -> {
                        // x runs along the viewer's right, depth away from the camera. Turned about mid-body.
                        float across = x * cos - (y - 0.9F) * sin;
                        float height = 0.9F + x * sin + (y - 0.9F) * cos;
                        buffer.addVertex(pose, depth * awayX - across * awayZ, height, across * awayX + depth * awayZ)
                                .setColor(argb);
                    }).draw(shape, drawn.color, drawn.strength, time, seed));
            poseStack.popPose();
        }
    }

    /** Eases between states so auras flare up, tighten and fade instead of popping. */
    private static final class Visual {
        private float strength;
        private float refinement = BASE_REFINEMENT;
        private float surge;
        // Animation clock. Accumulated so speeding up during a charge never makes the flames jump.
        private float time;
        private int color;
        private boolean started;
        private long last;

        private Visual(long now) {
            this.last = now;
        }

        private void advance(AbstractClientPlayer player, AuraState state, boolean wanted, long now) {
            float seconds = Math.min(0.1F, (now - last) / 1000.0F);
            last = now;
            surge = approach(surge, wanted && state.charging() ? 1.0F : 0.0F, seconds * 3.0F);
            time += seconds * (1.0F + 0.9F * surge);
            float targetStrength = 0.0F;
            if (wanted) {
                PlayerForm form = PlayerForms.find(state.source()).orElse(null);
                float target = form == null ? BASE_REFINEMENT : state.mastery() / 1000.0F;
                color = form != null ? form.auraColor() : player.getExistingData(ModAttachments.CHARACTER_APPEARANCE)
                        .orElse(CharacterAppearance.DEFAULT).auraColor();
                refinement = started ? approach(refinement, target, seconds * 1.5F) : target;
                started = true;
                // A transformation that is still charging builds up to full strength.
                targetStrength = state.rising() ? 0.7F : 1.0F;
            }
            float staged = AwakeningScene.aura(player);
            strength = staged < 0 ? approach(strength, targetStrength, seconds * 4.0F)
                    : approach(strength, staged, seconds * 9.0F);
        }

        private static float approach(float value, float target, float step) {
            return value < target ? Math.min(target, value + step) : Math.max(target, value - step);
        }
    }
}
