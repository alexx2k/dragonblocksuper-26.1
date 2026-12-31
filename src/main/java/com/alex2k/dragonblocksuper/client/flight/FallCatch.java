package com.alex2k.dragonblocksuper.client.flight;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.flight.FlightMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Someone who can fly catches themselves just before a fall would hurt, brakes and sets down. Jumping meanwhile keeps
 * them in the air. Fall damage itself is up to the server, which spares anyone able to fly.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class FallCatch {
    // Flight sheds 40% of a fall's speed each tick, so stopping takes 2.5 ticks' worth of falling.
    private static final double BRAKING_TICKS = 2.5;
    private static final double SETTLE_SPEED = 0.2;

    private static LocalPlayer caught;

    private FallCatch() {
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || player != Minecraft.getInstance().player) {
            return;
        }
        if (caught == player) {
            settle(player);
        } else if (isAboutToGetHurt(player)) {
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            caught = player;
        }
    }

    /** Sinks the last bit, so the player lands instead of hanging just above the ground. */
    private static void settle(LocalPlayer player) {
        if (FlightMode.of(player) != FlightMode.HOVER || player.input.keyPresses.jump()) {
            caught = null;
            return;
        }
        Vec3 motion = player.getDeltaMovement();
        if (motion.y > -SETTLE_SPEED) {
            player.setDeltaMovement(motion.x, -SETTLE_SPEED, motion.z);
        }
    }

    private static boolean isAboutToGetHurt(LocalPlayer player) {
        double speed = -player.getDeltaMovement().y;
        // Creative and other mods' flight are left alone. Ki flight is only granted while there is Ki.
        if (speed <= 0 || player.onGround() || !player.isAlive() || player.isSpectator()
                || player.getAbilities().flying || player.getAbilities().mayfly || !player.mayFly()
                || !Abilities.has(player, Abilities.FLIGHT) || player.isPassenger() || player.isFallFlying()
                || player.isInWater() || player.hasEffect(MobEffects.SLOW_FALLING)) {
            return false;
        }
        double stillSafe = player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE) - player.fallDistance;
        if (stillSafe > 0 && landsWithin(player, stillSafe)) {
            return false;
        }
        double braking = speed * BRAKING_TICKS;
        return landsWithin(player, braking) && player.level()
                .getBlockStates(player.getBoundingBox().expandTowards(0, -braking, 0))
                .noneMatch(block -> block.getFluidState().is(FluidTags.WATER));
    }

    private static boolean landsWithin(LocalPlayer player, double distance) {
        return !player.level().noCollision(player, player.getBoundingBox().expandTowards(0, -distance, 0));
    }
}
