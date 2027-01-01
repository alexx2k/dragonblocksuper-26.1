package com.alex2k.dragonblocksuper.client.form;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.ScreenEffects;
import com.alex2k.dragonblocksuper.client.aura.AuraMesh;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.client.ki.AwakeningFrame;
import com.alex2k.dragonblocksuper.client.look.HairChange;
import com.alex2k.dragonblocksuper.network.FlashPayload;
import com.alex2k.dragonblocksuper.player.form.Awakening;
import com.alex2k.dragonblocksuper.player.form.FormScene;
import com.alex2k.dragonblocksuper.player.form.PlayerForm;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jspecify.annotations.Nullable;

/** What the first time in a form looks like: everyone sees the fighter, and the fighter gets a film of it. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class AwakeningScene {
    private static final int BARS = 14;
    /** The view goes back behind the player's eyes at the end. */
    private static final int RETURN = 16;
    private static final int PULSE = 7;
    /** How long hair takes to reach its full length. */
    private static final int GROWTH = 20;
    /** The camera is behind them this much earlier, to see it short first. */
    private static final int BEHIND = 8;
    /** Above this much of it, sparks fly. */
    private static final float SPARKS = 0.35F;
    /** Turns a mouse sensitivity into no movement at all. */
    private static final double NO_TURN = -1 / 3.0;
    private static final Set<Identifier> LAYERS = Set.of(layer("flash"), layer("awakening"), layer("skip_scene"));
    private static final Map<Player, Track> TRACKS = new WeakHashMap<>();

    private static @Nullable LocalPlayer star;
    private static CameraType before = CameraType.FIRST_PERSON;

    /** @param from the form they were in before, or null */
    private record Track(Identifier form, @Nullable PlayerForm from, int start) {
    }

    /** Where the camera is round the head: turn from straight behind, pitch, distance, and zoom. */
    private record View(float turn, float pitch, float distance, float zoom) {
        private View mix(View to, float t) {
            return new View(Mth.lerp(t, turn, to.turn), Mth.lerp(t, pitch, to.pitch),
                    Mth.lerp(t, distance, to.distance), Mth.lerp(t, zoom, to.zoom));
        }
    }

    private AwakeningScene() {
    }

    private static Identifier layer(String name) {
        return Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, name);
    }

    private static float partialTick() {
        return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
    }

    // What others ask about any player

    /** Ticks since a player's scene began, or -1 without one. */
    public static float time(Player player, float partialTick) {
        Track track = TRACKS.get(player);
        return track == null ? -1 : player.tickCount - track.start + partialTick;
    }

    public static @Nullable PlayerForm form(Player player) {
        Track track = TRACKS.get(player);
        return track == null ? null : PlayerForms.find(track.form).orElse(null);
    }

    public static @Nullable FormScene scene(Player player) {
        var form = form(player);
        return form == null ? null : form.scene();
    }

    /** How strongly the new form shows through, from 0 to 1. Later ones last longer. */
    private static float pulse(FormScene scene, float time) {
        for (int i = scene.pulses().size() - 1; i >= 0; i--) {
            float age = time - scene.pulses().get(i);
            if (age >= 0) {
                float length = PULSE * (0.7F + 0.5F * i / scene.pulses().size());
                return age < 1 ? age : Math.max(0, 1 - (age - 1) / length);
            }
        }
        return 0;
    }

    /** The form to draw. At the burst it may take a moment for the server to say so. */
    public static @Nullable PlayerForm shown(Player player, @Nullable PlayerForm active) {
        var scene = scene(player);
        return scene != null && time(player, partialTick()) >= scene.burst() ? form(player) : active;
    }

    /** Hair stirs, rises with every push, and a little later takes the colour too. Null once it is done. */
    public static @Nullable HairChange hair(Player player) {
        var scene = scene(player);
        float time = time(player, partialTick());
        float done = scene == null ? 1 : part(time, scene.burst(), scene.burst() + 4);
        if (done >= 1) {
            return null;
        }
        float pulse = pulse(scene, time);
        // Each push nearly makes it, then slips back, though never quite as far as before.
        float push = smooth(pulse * 1.3F);
        float late = pushes(scene, time) / (float) scene.pulses().size();
        float shape = Mth.lerp(push * (0.70F + 0.28F * late), 0.60F * climbed(scene, time, 0), 1);
        float color = Mth.lerp(push * (0.35F + 0.65F * late), 0.55F * climbed(scene, time, 1), 1);
        if (scene.grows()) {
            // Brows are gone before the camera leaves the face. The rest takes its shape as it shoots out.
            color = Math.max(color, smooth(part(time, scene.pulses().getLast(), scene.turn() - BEHIND - 2)));
            shape = Mth.lerp(smooth(part(time, scene.turn(), scene.turn() + GROWTH / 2.0F)), shape, 1);
        }
        // The server changes the form at the burst, and the hair must not start over from that.
        var from = TRACKS.get(player).from;
        return new HairChange(from, Mth.lerp(done, shape, 1), grown(scene, time), Mth.lerp(done, color, 1),
                smooth((time - 16) / 26) * (1 - done), time);
    }

    /** How far the hair down the back has grown, from 0 to 1. Always 1 in scenes that are not about that. */
    private static float grown(FormScene scene, float time) {
        if (!scene.grows()) {
            return 1;
        }
        // A little with every push, half of it lost again. Then all the way in one go.
        float before = 0.16F * climbed(scene, time, 0) + 0.14F * smooth(pulse(scene, time) * 1.3F);
        return Mth.lerp(smooth(part(time, scene.turn(), scene.turn() + GROWTH)), before, 1);
    }

    private static int pushes(FormScene scene, float time) {
        return (int) scene.pulses().stream().filter(at -> at <= time).count();
    }

    /** From 0 to 1 in a step for every pulse, leaving out the first few. */
    private static float climbed(FormScene scene, float time, int leaveOut) {
        float sum = 0;
        for (int i = leaveOut; i < scene.pulses().size(); i++) {
            sum += smooth((time - scene.pulses().get(i)) / 13);
        }
        return sum / (scene.pulses().size() - leaveOut);
    }

    /** Nothing may cover the hair, of all things, for these few seconds. */
    public static void bareHead(Player player, AvatarRenderState state) {
        if (TRACKS.containsKey(player)) {
            state.headEquipment = ItemStack.EMPTY;
            state.headItem.clear();
            state.wornHeadType = null;
        }
    }

    /** The aura lights up whoever it comes from, however dark the night is. */
    public static int light(Player player, int coords) {
        var scene = scene(player);
        if (scene == null) {
            return coords;
        }
        float time = time(player, partialTick());
        float glow = time < scene.cry() ? 7 * smooth(time / 30) + 7 * pulse(scene, time)
                : 15 * (1 - smooth(part(time, scene.end() - RETURN, scene.end())));
        return LightCoordsUtil.withBlock(coords, Math.max(LightCoordsUtil.block(coords), Math.round(glow)));
    }

    public static @Nullable AwakeningFrame frame(Player player, float partialTick) {
        var scene = scene(player);
        if (scene == null) {
            return null;
        }
        float time = time(player, partialTick);
        var frame = new AwakeningFrame(scene, time, pulse(scene, time));
        return frame.amount() <= 0 ? null : frame;
    }

    /** How strong the aura is meant to be, or -1 to leave it alone. */
    public static float aura(Player player) {
        var scene = scene(player);
        if (scene == null) {
            return -1;
        }
        float time = time(player, partialTick());
        return time >= scene.cry() ? 1 : time >= scene.turn() ? 0 : pulse(scene, time);
    }

    // The player's own film

    public static boolean isPlaying() {
        return star != null;
    }

    /** Whether there is anything left worth skipping. */
    public static boolean isBuilding() {
        var scene = star == null ? null : scene(star);
        return scene != null && time(star, 0) < scene.burst();
    }

    /** What is remembered as seen, or null. */
    public static @Nullable Identifier watching() {
        return star == null || form(star) == null ? null : form(star).id().withPrefix("awakening/");
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            TRACKS.clear();
            finish();
            return;
        }
        if (minecraft.isPaused()) {
            return;
        }
        for (Player player : minecraft.level.players()) {
            var form = Awakening.of(player);
            if (form.equals(PlayerForms.BASE)) {
                TRACKS.remove(player);
            } else {
                TRACKS.computeIfAbsent(player, ignored -> new Track(form, PlayerForms.active(player).orElse(null), player.tickCount));
                particles(player);
            }
        }
        boolean wanted = TRACKS.containsKey(minecraft.player) && minecraft.player.isAlive();
        if (star != null && (star != minecraft.player || !wanted)) {
            finish();
        }
        if (wanted) {
            if (star == null) {
                star = minecraft.player;
                before = minecraft.options.getCameraType();
                star.input = new ClientInput();
                star.setSprinting(false);
            }
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            direct();
        }
    }

    private static void finish() {
        if (star != null) {
            star.input = new KeyboardInput(Minecraft.getInstance().options);
            Minecraft.getInstance().options.setCameraType(before);
            star = null;
        }
    }

    /** Shakes and flashes. */
    private static void direct() {
        var scene = scene(star);
        var form = form(star);
        if (scene == null || form == null) {
            return;
        }
        int time = (int) time(star, 0);
        if (time == scene.burst()) {
            ScreenEffects.shake(1);
            ScreenEffects.flash(new FlashPayload(AuraMesh.lighten(form.auraColor(), 0.75F), 16));
        } else if (time > scene.burst() && time < scene.burst() + 30) {
            ScreenEffects.shake(0.55F);
        } else if (time >= scene.cry() && time < scene.burst()) {
            ScreenEffects.shake(0.5F);
        } else if (time < scene.turn()) {
            float near = time / (float) scene.turn();
            ScreenEffects.shake(0.30F * near + 0.45F * near * pulse(scene, time));
        }
    }

    /** The ground gives way: dust and stones rise, then are blown out in a ring. */
    private static void particles(Player player) {
        var scene = scene(player);
        var form = form(player);
        var level = player.level();
        if (scene == null || form == null) {
            return;
        }
        int time = (int) time(player, 0);
        var random = player.getRandom();
        var ground = level.getBlockState(player.getBlockPosBelowThatAffectsMyMovement());
        boolean burst = time == scene.burst();
        float near = Mth.clamp((time - 24) / (float) (scene.turn() - 24), 0, 1);
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera().position();
        int stones = burst ? 70 : time < scene.turn() || scene.grows() && time < scene.burst() ? Math.round(near * 4) : 0;
        if (!ground.isAir()) {
            var stone = new BlockParticleOption(ParticleTypes.DUST_PILLAR, ground);
            for (int i = 0; i < stones; i++) {
                float angle = random.nextFloat() * Mth.TWO_PI;
                float far = burst ? 1.2F + random.nextFloat() * 3.4F : 0.8F + random.nextFloat() * 2.4F;
                double x = player.getX() + Mth.cos(angle) * far;
                double z = player.getZ() + Mth.sin(angle) * far;
                // Not right in front of the lens, nor where it is about to be.
                if (camera.distanceToSqr(x, camera.y, z) < 2.2 * 2.2 || filmed(player, x, z, scene)) {
                    continue;
                }
                level.addParticle(stone, x, player.getY() + 0.1, z, 0, burst ? 0.5 : 0.10 + 0.25 * near, 0);
            }
        }
        if (burst) {
            for (int i = 0; i < 28; i++) {
                float angle = Mth.TWO_PI * i / 28;
                if (filmed(player, player.getX() + Mth.cos(angle), player.getZ() + Mth.sin(angle), scene)) {
                    continue;
                }
                level.addParticle(ParticleTypes.POOF, player.getX() + Mth.cos(angle), player.getY() + 0.2,
                        player.getZ() + Mth.sin(angle), Mth.cos(angle) * 0.28, 0.02, Mth.sin(angle) * 0.28);
            }
        } else if (time > scene.cry() || pulse(scene, time) > SPARKS) {
            var spark = new DustParticleOptions(AuraMesh.lighten(form.auraColor(), 0.3F), 0.8F);
            for (int i = 0; i < 2; i++) {
                level.addParticle(spark, player.getRandomX(1.1), player.getRandomY(), player.getRandomZ(1.1), 0, 0.1, 0);
            }
        }
    }

    /** Whether a spot on the ground lies between the fighter and where the camera films them from. */
    private static boolean filmed(Player player, double x, double z, FormScene scene) {
        // As the camera counts: 0 straight behind, 180 in front.
        float way = (float) Math.toDegrees(Mth.atan2(z - player.getZ(), x - player.getX())) + 90 - player.getYRot();
        return Math.abs(Mth.wrapDegrees(way - 194)) < 34 || scene.grows() && Math.abs(Mth.wrapDegrees(way - 36)) < 34;
    }

    // Camera

    private static View view(FormScene scene, float time) {
        int burst = scene.burst();
        int first = scene.pulses().getFirst();
        int close = scene.pulses().get(scene.pulses().size() / 2) - 3;
        if (time < first - 3) {
            // Round to the front, closing in.
            return new View(130, 14, 6, 1).mix(new View(172, 4, 3.8F, 0.9F), smooth(time / (first - 3)));
        } else if (time < close) {
            // From below and to the side.
            return new View(226, -16, 3.2F, 0.9F).mix(new View(212, -14, 2.7F, 0.9F), part(time, first - 3, close));
        } else if (time < scene.turn() - (scene.grows() ? BEHIND : 0)) {
            // The face.
            return new View(176, 2, 1.9F, 0.85F).mix(new View(184, -3, 1.45F, 0.75F),
                    part(time, close, scene.turn()));
        } else if (time < burst && scene.grows()) {
            // Behind them, drawing back as the hair comes down.
            return new View(24, 12, 2.4F, 0.9F).mix(new View(48, -4, 4.3F, 0.92F),
                    smooth(part(time, scene.turn() - 2, burst - 6)));
        } else if (time < burst) {
            // Far off, and very quiet.
            return new View(196, -6, 6.4F, 0.9F).mix(new View(194, -6, 5.9F, 0.88F), part(time, scene.turn(), burst));
        }
        float thrown = part(time, burst, burst + 12);
        float round = smooth(part(time, burst + 6, scene.end()));
        return new View(194, -8, 5.2F, 1).mix(new View(190, -13, 7.4F, 1.08F), 1 - (1 - thrown) * (1 - thrown))
                .mix(new View(154, -7, 5.4F, 0.95F), round);
    }

    private static float part(float time, float from, float to) {
        return Mth.clamp((time - from) / (to - from), 0, 1);
    }

    private static float smooth(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static @Nullable View view() {
        var scene = star == null ? null : scene(star);
        if (scene == null) {
            return null;
        }
        float time = time(star, partialTick());
        var home = new View(0, star.getXRot(), before.isFirstPerson() ? 2.4F : 4, 1);
        return view(scene, time).mix(home, smooth(part(time, scene.end() - RETURN, scene.end())));
    }

    /** Early, so that the shaking adds to it. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void angles(ViewportEvent.ComputeCameraAngles event) {
        View view = view();
        if (view != null) {
            event.setYaw(star.getYRot() + view.turn);
            event.setPitch(view.pitch);
        }
    }

    @SubscribeEvent
    public static void distance(CalculateDetachedCameraDistanceEvent event) {
        View view = view();
        if (view != null) {
            event.setDistance(view.distance);
        }
    }

    @SubscribeEvent
    public static void zoom(ViewportEvent.ComputeFov event) {
        View view = event.usedConfiguredFov() ? view() : null;
        if (view != null) {
            var scene = scene(star);
            float home = smooth(part(time(star, partialTick()), scene.end() - RETURN, scene.end()));
            // The same picture whatever field of view the player likes.
            event.setFOV(Mth.lerp(home, 62 * view.zoom, event.getFOV()));
        }
    }

    // The world goes dark round the fighter

    private static float dark() {
        var scene = star == null ? null : scene(star);
        if (scene == null) {
            return 0;
        }
        float time = time(star, partialTick());
        // A little light comes back with the burst, and the day only at the very end.
        return 0.92F * smooth(time / 26) * (1 - 0.14F * smooth(part(time, scene.burst(), scene.burst() + 30)))
                * (1 - smooth(part(time, scene.end() - 26, scene.end() - 2)));
    }

    @SubscribeEvent
    public static void fogColor(ViewportEvent.ComputeFogColor event) {
        float dark = dark();
        if (dark > 0) {
            var scene = scene(star);
            int glow = form(star).auraColor();
            float light = 0.16F * pulse(scene, time(star, partialTick()));
            event.setRed(Mth.lerp(dark, event.getRed(), 0.02F + light * (glow >> 16 & 255) / 255));
            event.setGreen(Mth.lerp(dark, event.getGreen(), 0.03F + light * (glow >> 8 & 255) / 255));
            event.setBlue(Mth.lerp(dark, event.getBlue(), 0.07F + light * (glow & 255) / 255));
        }
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.RenderFog event) {
        float dark = dark();
        if (dark > 0) {
            var fog = event.getFogData();
            fog.environmentalStart = near(dark, fog.environmentalStart, 5);
            fog.environmentalEnd = near(dark, fog.environmentalEnd, 24);
            fog.skyEnd = near(dark, fog.skyEnd, 8);
            fog.cloudEnd = near(dark, fog.cloudEnd, 8);
        }
    }

    /** Evenly to the eye, although it starts hundreds of blocks away. */
    private static float near(float dark, float from, float to) {
        return from <= to ? from : (float) (from * Math.pow(to / from, dark));
    }

    // Controls

    @SubscribeEvent
    public static void holdView(CalculatePlayerTurnEvent event) {
        if (star != null) {
            event.setMouseSensitivity(NO_TURN);
            event.setCinematicCameraEnabled(false);
        }
    }

    @SubscribeEvent
    public static void holdHands(InputEvent.InteractionKeyMappingTriggered event) {
        if (star != null) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    // Screen

    @SubscribeEvent
    public static void hideHud(RenderGuiLayerEvent.Pre event) {
        if (star != null && !LAYERS.contains(event.getName())) {
            event.setCanceled(true);
        }
    }

    /** Height of the black bars. */
    public static int bar(int height) {
        return Math.max(24, height / 9);
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        var scene = star == null ? null : scene(star);
        var form = star == null ? null : form(star);
        if (scene == null || form == null) {
            return;
        }
        float time = time(star, deltaTracker.getGameTimeDeltaPartialTick(false));
        float in = smooth(time / BARS) * (1 - smooth(part(time, scene.end() - BARS, scene.end())));
        int width = g.guiWidth();
        int height = g.guiHeight();
        int bar = Math.round(bar(height) * in);
        g.fill(0, 0, width, bar, 0xFF000000);
        g.fill(0, height - bar, width, height, 0xFF000000);

        float from = scene.burst() + 16;
        float seen = smooth(part(time, from, from + 10)) * (1 - smooth(part(time, scene.end() - 20, scene.end() - 8)));
        if (seen > 0.05F) {
            var font = Minecraft.getInstance().font;
            var name = Component.translatable(form.translationKey());
            float scale = Math.min(3, (width - 24) / (float) font.width(name));
            float settle = scale * (1.12F - 0.12F * smooth(part(time, from, from + 14)));
            int alpha = Math.round(seen * 255) << 24;
            int y = height - bar(height) - 44;
            g.pose().pushMatrix();
            g.pose().translate(width / 2.0F, y);
            g.pose().scale(settle, settle);
            g.centeredText(font, name, 0, 0, alpha | AuraMesh.lighten(form.auraColor(), 0.25F) & 0xFFFFFF);
            g.pose().popMatrix();
            g.centeredText(font, Component.translatable(scene.lineKey()), width / 2, y + 28,
                    alpha | ClassicUi.TEXT & 0xFFFFFF);
        }
    }
}
