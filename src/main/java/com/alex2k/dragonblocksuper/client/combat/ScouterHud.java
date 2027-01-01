package com.alex2k.dragonblocksuper.client.combat;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.client.gui.ClassicUi;
import com.alex2k.dragonblocksuper.item.ScouterItem;
import com.alex2k.dragonblocksuper.network.PowerReadingPayload;
import com.alex2k.dragonblocksuper.network.ScanPayload;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/** The inside of a worn scouter: a tinted lens at the edge of the view with a reading of whoever is in sight. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class ScouterHud {
    private static final String KEY = "hud.dragonblocksuper.scouter.";
    private static final int WIDTH = 92;
    private static final int HEIGHT = 74;
    private static final int ASK_EVERY = 10;
    /** How long the digits run before a new reading settles. */
    private static final float SETTLE_TICKS = 12;

    private static @Nullable LivingEntity seen;
    private static int askedAt;
    private static int seenAt;
    private static int power = -1;

    private ScouterHud() {
    }

    public static void read(PowerReadingPayload reading) {
        if (seen != null && seen.getId() == reading.entity()) {
            power = reading.power();
        }
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        var player = Minecraft.getInstance().player;
        if (player == null || !player.isAlive() || ScouterItem.worn(player).isEmpty()) {
            seen = null;
            return;
        }
        var looked = LockOn.target() != null ? LockOn.target() : lookedAt(player);
        // With nobody in sight it reads its wearer.
        LivingEntity now = looked == null ? player : looked;
        if (now != seen) {
            seen = now;
            seenAt = player.tickCount;
            power = -1;
            if (looked != null) {
                Minecraft.getInstance().getSoundManager().play(
                        SimpleSoundInstance.forUI(ModSounds.GADGET_SCOUTER_READ.get(), 1, 0.25F));
            }
            askedAt = player.tickCount - ASK_EVERY + 2;
        }
        if (player.tickCount - askedAt >= ASK_EVERY || player.tickCount < askedAt) {
            askedAt = player.tickCount;
            ClientPacketDistributor.sendToServer(new ScanPayload(seen.getId()));
        }
    }

    private static @Nullable LivingEntity lookedAt(LocalPlayer player) {
        Vec3 from = player.getEyePosition();
        Vec3 to = from.add(player.getLookAngle().scale(ScanPayload.RANGE - 2));
        var wall = player.level().clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
        var hit = ProjectileUtil.getEntityHitResult(player.level(), player, from, wall.getLocation(),
                player.getBoundingBox().expandTowards(to.subtract(from)).inflate(1),
                entity -> entity instanceof LivingEntity && !(entity instanceof ArmorStand) && entity.isAlive()
                        && !entity.isSpectator() && !entity.isInvisibleTo(player) && entity != player.getVehicle(), 0.35F);
        return hit != null && hit.getEntity() instanceof LivingEntity living ? living : null;
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker deltaTracker) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || seen == null || minecraft.options.hideGui || player.isSpectator()
                || !(ScouterItem.worn(player).getItem() instanceof ScouterItem scouter)) {
            return;
        }
        boolean right = ScouterItem.overRightEye(ScouterItem.worn(player));
        int rgb = scouter.lens().color();
        int line = 0xFF000000 | rgb;
        int x = right ? g.guiWidth() - WIDTH : 0;
        int y = Math.max(28, g.guiHeight() / 2 - HEIGHT / 2 - 14);
        if (minecraft.options.getCameraType().isFirstPerson()) {
            lens(g, x, y, right, rgb);
        } else {
            g.fill(x, y + 2, x + WIDTH, y + HEIGHT - 2, 0x90050810);
        }

        var font = minecraft.font;
        int inner = right ? x + 14 : x + 6;
        int width = WIDTH - 20;
        boolean self = seen == player;
        ClassicUi.text(g, font, self ? Component.translatable(KEY + "you") : seen.getDisplayName(), inner, y + 9, width,
                ClassicUi.TEXT);
        g.fill(inner, y + 19, inner + width, y + 20, 0x90000000 | rgb);
        g.text(font, Component.translatable(KEY + "power"), inner, y + 24, line);

        float age = player.tickCount - seenAt + deltaTracker.getGameTimeDeltaPartialTick(false);
        String number = power < 0 || age < SETTLE_TICKS ? digits((int) age, power) : grouped(power);
        g.pose().pushMatrix();
        g.pose().translate(inner, y + 34);
        // Doubled, unless a huge number would leave the lens.
        float scale = Mth.clamp((float) width / Math.max(1, font.width(number)), 0.5F, 2);
        g.pose().scale(scale >= 2 ? 2 : scale >= 1 ? 1 : scale);
        g.text(font, number, 0, 0, power < 0 || age < SETTLE_TICKS ? line : ClassicUi.TEXT);
        g.pose().popMatrix();

        int percent = Math.round(100 * seen.getHealth() / Math.max(1, seen.getMaxHealth()));
        g.text(font, Component.translatable(KEY + "health", Mth.clamp(percent, 0, 100)), inner, y + 55, line);
        if (!self) {
            ClassicUi.right(g, font, Component.translatable(KEY + "distance", Math.round(player.distanceTo(seen))),
                    inner + width, y + 55, line);
        }
    }

    /** Running digits while it is still working the answer out. */
    private static String digits(int age, int power) {
        int length = power < 0 ? 3 : Integer.toString(power).length();
        var text = new StringBuilder();
        for (int i = 0; i < length; i++) {
            text.append((char) ('0' + Math.floorMod(age * 7 + i * 3 + age * i, 10)));
        }
        return text.toString();
    }

    private static String grouped(int number) {
        return String.format(Locale.ROOT, "%,d", number);
    }

    /** Clear glass with a bright rim that is open toward the edge of the screen. */
    private static void lens(GuiGraphicsExtractor g, int x, int y, boolean right, int rgb) {
        int glass = 0x2C000000 | rgb;
        int rim = 0xB0000000 | rgb;
        int cut = 8;
        for (int row = 0; row < HEIGHT; row++) {
            int in = Math.max(0, cut - Math.min(row, HEIGHT - 1 - row));
            int from = right ? x + in : x;
            int to = right ? x + WIDTH : x + WIDTH - in;
            // A dark layer first, so the text can be read against the sky.
            g.fill(from, y + row, to, y + row + 1, 0x70050810);
            g.fill(from, y + row, to, y + row + 1, row % 3 == 0 ? glass + 0x0A000000 : glass);
            if (row == 0 || row == HEIGHT - 1) {
                g.fill(from, y + row, to, y + row + 1, rim);
            } else {
                int edge = right ? from : to - 1;
                g.fill(edge, y + row, edge + 1, y + row + 1, rim);
            }
        }
    }
}
