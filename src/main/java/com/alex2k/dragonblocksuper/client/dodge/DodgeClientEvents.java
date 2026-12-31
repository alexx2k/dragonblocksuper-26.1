package com.alex2k.dragonblocksuper.client.dodge;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.network.DodgeStartPayload;
import com.alex2k.dragonblocksuper.player.dodge.Dodge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Moves the local player through a dodge the server accepted, and remembers the cooldown for the icon. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class DodgeClientEvents {
    // Blocks per tick. Held keys add a little more, for about 4 blocks in all.
    private static final double SPEED = 0.72;
    private static final double EXIT_SPEED = 0.12;

    private static LocalPlayer dodger;
    private static Vec3 direction = Vec3.ZERO;
    private static int ticksLeft;
    private static long readyTick;
    private static int cooldownTicks;

    private DodgeClientEvents() {
    }

    @SubscribeEvent
    public static void registerPayloads(RegisterClientPayloadHandlersEvent event) {
        event.register(DodgeStartPayload.TYPE, DodgeClientEvents::start);
    }

    private static void start(DodgeStartPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof LocalPlayer player)) {
            return;
        }
        dodger = player;
        direction = new Vec3(payload.x(), 0, payload.z());
        ticksLeft = Dodge.BURST_TICKS;
        cooldownTicks = payload.cooldownTicks();
        readyTick = player.level().getGameTime() + cooldownTicks;
    }

    public static boolean isDodging() {
        return dodger != null;
    }

    /** How much of the cooldown is left, from 1 down to 0. */
    public static float cooldown(float partialTick) {
        var level = Minecraft.getInstance().level;
        if (level == null || cooldownTicks <= 0) {
            return 0;
        }
        return Math.clamp((readyTick - level.getGameTime() - partialTick) / cooldownTicks, 0.0F, 1.0F);
    }

    @SubscribeEvent
    public static void move(PlayerTickEvent.Pre event) {
        if (dodger == null || event.getEntity() != dodger) {
            return;
        }
        if (!dodger.isAlive() || dodger.isPassenger()) {
            dodger = null;
            return;
        }
        // Level flight through the air. A slight push down on the ground keeps steps climbable.
        double y = dodger.onGround() ? -0.08 : 0;
        if (ticksLeft-- > 0) {
            dodger.setDeltaMovement(direction.x * SPEED, y, direction.z * SPEED);
        } else {
            // Air has little drag, so shed the speed here or a dodge in flight would slide on.
            dodger.setDeltaMovement(direction.x * EXIT_SPEED, y, direction.z * EXIT_SPEED);
            dodger = null;
        }
    }

    @SubscribeEvent
    public static void reset(ClientPlayerNetworkEvent.LoggingOut event) {
        dodger = null;
        readyTick = 0;
        cooldownTicks = 0;
    }

    /** A new body after death starts with the dodge ready, as on the server. */
    @SubscribeEvent
    public static void respawn(ClientPlayerNetworkEvent.Clone event) {
        dodger = null;
        if (!event.getOldPlayer().isAlive()) {
            readyTick = 0;
        }
    }
}
