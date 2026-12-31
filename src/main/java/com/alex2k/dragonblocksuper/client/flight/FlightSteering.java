package com.alex2k.dragonblocksuper.client.flight;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.dodge.DodgeClientEvents;
import com.alex2k.dragonblocksuper.player.flight.FlightMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;

/**
 * Sprint flight goes wherever the player looks, up and down included. Vanilla only pushes a flying player level, so
 * this turns that push toward the view before each move. Hovering is left exactly as in Creative.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class FlightSteering {
    // How vanilla moves a flying player each tick: input scale, drag, the drag it uses on height, and the push of the
    // jump and sneak keys as a multiple of flying speed.
    private static final double INPUT = 0.98;
    private static final double DRAG = 0.91;
    private static final double HEIGHT_DRAG = 0.6;
    private static final double KEY_PUSH = 3.0;

    private static LocalPlayer steered;
    private static double lastRise;

    private FlightSteering() {
    }

    @SubscribeEvent
    public static void steer(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) {
            return;
        }
        var input = event.getInput();
        var move = input.getMoveVector();
        if (FlightMode.of(player) != FlightMode.SPRINT || !input.hasForwardImpulse() || player.isPassenger()
                || player.isUsingItem() || DodgeClientEvents.isDodging()
                || Minecraft.getInstance().getCameraEntity() != player) {
            steered = null;
            return;
        }

        int keys = (input.keyPresses.jump() ? 1 : 0) - (input.keyPresses.shift() ? 1 : 0);
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        Vec3 ahead = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 left = new Vec3(Mth.cos(yaw), 0, Mth.sin(yaw));
        Vec3 wanted = player.getLookAngle().scale(move.y).add(left.scale(move.x)).add(0, keys, 0)
                .normalize().scale(INPUT);
        // Vanilla is about to add this level push by itself. Diagonals count as a full push.
        Vec3 level = ahead.scale(move.y).add(left.scale(move.x)).normalize()
                .scale(Math.min(1, INPUT / Math.max(Math.abs(move.x), Math.abs(move.y))));

        double speed = player.getAbilities().getFlyingSpeed();
        double push = speed * 2;
        Vec3 motion = player.getDeltaMovement();
        // Vanilla brakes height harder than the rest. Undo that, unless something else moved the player since.
        double rise = motion.y;
        if (steered == player && Math.abs(rise - lastRise * HEIGHT_DRAG) < 0.01) {
            rise = player.verticalCollision ? 0 : lastRise * DRAG;
        }
        rise += wanted.y * push;
        steered = player;
        lastRise = rise;
        player.setDeltaMovement(motion.x + (wanted.x - level.x) * push, rise - keys * speed * KEY_PUSH,
                motion.z + (wanted.z - level.z) * push);
    }
}
