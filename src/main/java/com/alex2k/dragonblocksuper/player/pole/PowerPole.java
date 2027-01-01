package com.alex2k.dragonblocksuper.player.pole;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.item.ModItems;
import com.alex2k.dragonblocksuper.move.KiAttacks;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.progression.Feats;
import com.alex2k.dragonblocksuper.player.pole.PoleState.Use;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The staff that grows. Let go after winding up and it shoots out, hitting everyone in its way. Aimed at the ground, it
 * lifts its owner instead.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class PowerPole {
    /** Let go sooner and nothing happens. */
    public static final int LEAST_TICKS = 5;
    public static final int FULL_TICKS = 20;
    public static final float SHORTEST = 4.5F;
    public static final float LONGEST = 14;
    /** Looking down at least this far means up. */
    public static final float VAULT_PITCH = 50;
    private static final int THRUST_TICKS = 7;
    private static final int COOLDOWN = 24;
    private static final double GROUND_WITHIN = 4.5;
    /** The fall a vault can cause by itself, which costs nothing. */
    private static final double SAFE_FALL = 15;
    private static final double WIDTH = 0.3;

    private static final class Active {
        private PoleState state = PoleState.NONE;
        private int age;
        private float charge;
        private final Set<Entity> struck = new HashSet<>();
        /** From leaving the ground with the pole until a moment after landing. */
        private boolean lifted;
        private boolean airborne;
        private int landed;
    }

    private static final Map<UUID, Active> ACTIVE = new HashMap<>();
    private static int serial;

    private PowerPole() {
    }

    public static PoleState state(Player player) {
        return player.getExistingData(ModAttachments.POLE).orElse(PoleState.NONE);
    }

    /** From 0 to 1 for a time it was wound up. */
    public static float charge(float ticks) {
        return Mth.clamp(ticks / FULL_TICKS, 0, 1);
    }

    /** The player let go. */
    public static void release(ServerPlayer player, int ticksHeld) {
        if (ticksHeld < LEAST_TICKS || !player.isAlive() || player.isSpectator() || player.isPassenger()
                || state(player).use() != Use.NONE) {
            return;
        }
        var active = ACTIVE.computeIfAbsent(player.getUUID(), id -> new Active());
        active.charge = charge(ticksHeld);
        active.age = 0;
        active.struck.clear();
        player.getCooldowns().addCooldown(ModItems.POWER_POLE.toStack(), COOLDOWN);
        var ground = player.getXRot() >= VAULT_PITCH ? ground(player) : null;
        if (ground != null) {
            vault(player, active, ground);
        } else {
            float length = Mth.lerp(active.charge, SHORTEST, LONGEST);
            show(player, active, new PoleState(Use.THRUST, ++serial, length, THRUST_TICKS, Vec3.ZERO));
            player.level().playSound(null, player.blockPosition(), ModSounds.DODGE_STEP.get(), SoundSource.PLAYERS, 1,
                    1.3F - active.charge * 0.4F);
        }
    }

    private static void show(ServerPlayer player, Active active, PoleState state) {
        active.state = state;
        player.setData(ModAttachments.POLE, state);
    }

    private static Vec3 ground(ServerPlayer player) {
        Vec3 from = player.getEyePosition();
        var hit = player.level().clip(new ClipContext(from, from.add(player.getLookAngle().scale(GROUND_WITHIN)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : null;
    }

    private static void vault(ServerPlayer player, Active active, Vec3 ground) {
        double up = 0.72 + 0.78 * active.charge;
        Vec3 flat = Vec3.directionFromRotation(0, player.getYRot());
        Vec3 moving = player.getDeltaMovement();
        player.setDeltaMovement(flat.scale(0.12 + 0.3 * active.charge).add(moving.x * 0.5, up, moving.z * 0.5));
        player.hurtMarked = true;
        player.resetFallDistance();
        active.lifted = true;
        active.airborne = false;
        active.landed = 0;
        // Until the way up is nearly over.
        int ticks = Math.round((float) (up * 9.5));
        show(player, active, new PoleState(Use.VAULT, ++serial, 0, ticks, ground));
        var level = player.level();
        level.playSound(null, player.blockPosition(), ModSounds.DODGE_STEP.get(), SoundSource.PLAYERS, 1, 0.8F);
        level.sendParticles(ParticleTypes.POOF, ground.x, ground.y + 0.1, ground.z, 10, 0.3, 0.05, 0.3, 0.04);
        Feats.grant(player, "power_pole");
    }

    /** Every tick for every player. */
    public static void tick(ServerPlayer player) {
        var active = ACTIVE.get(player.getUUID());
        if (active == null) {
            return;
        }
        if (active.lifted) {
            boolean down = player.onGround() || player.isInWater() || player.getAbilities().flying;
            active.airborne |= !down;
            active.landed = down && active.airborne ? active.landed + 1 : 0;
            // The fall itself is counted around the same time, in no fixed order.
            active.lifted = active.landed < 3;
        }
        if (active.state.use() == Use.NONE) {
            active.age++;
            return;
        }
        if (!player.isAlive() || player.isSpectator() || !player.isHolding(ModItems.POWER_POLE.get())
                || ++active.age > active.state.duration()) {
            show(player, active, PoleState.NONE);
            return;
        }
        if (active.state.use() == Use.THRUST && active.age <= PoleState.GROW_TICKS) {
            thrust(player, active);
        } else if (active.state.use() == Use.VAULT && active.age > 3 && player.onGround() && active.age < active.state.ticks()) {
            // Something stopped the way up, such as a ceiling.
            show(player, active, new PoleState(Use.VAULT, active.state.serial(), 0, active.age, active.state.base()));
        }
    }

    private static void thrust(ServerPlayer player, Active active) {
        ServerLevel level = player.level();
        Vec3 from = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double reach = active.state.length() * active.state.grown(active.age);
        var wall = level.clip(new ClipContext(from, from.add(look.scale(reach)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        boolean stopped = wall.getType() == HitResult.Type.BLOCK;
        if (stopped) {
            reach = wall.getLocation().distanceTo(from);
        }
        Vec3 to = from.add(look.scale(reach));
        for (var target : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox()
                .expandTowards(look.scale(reach)).inflate(1))) {
            if (target != player && target.isAlive() && KiAttacks.canHit(player, target) && !active.struck.contains(target)
                    && target.getBoundingBox().inflate(WIDTH).clip(from, to).isPresent()) {
                active.struck.add(target);
                strike(player, target, active.charge, look);
            }
        }
        if (stopped && active.state.length() > reach + 0.1) {
            // It goes no farther than the wall.
            level.sendParticles(ParticleTypes.POOF, to.x, to.y, to.z, 6, 0.1, 0.1, 0.1, 0.03);
            level.playSound(null, to.x, to.y, to.z, ModSounds.GUARD_BLOCK.get(), SoundSource.PLAYERS, 0.6F, 1.2F);
            show(player, active, new PoleState(Use.THRUST, active.state.serial(), (float) Math.max(0.5, reach), THRUST_TICKS,
                    Vec3.ZERO));
        }
    }

    private static void strike(ServerPlayer player, LivingEntity target, float charge, Vec3 look) {
        float damage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE) * (0.7F + 0.6F * charge);
        if (target.hurtServer(player.level(), player.damageSources().playerAttack(player), damage)) {
            target.knockback(0.4 + 0.9 * charge, -look.x, -look.z);
            player.level().playSound(null, target.blockPosition(), ModSounds.KI_IMPACT.get(), SoundSource.PLAYERS, 0.7F, 1.2F);
            player.level().sendParticles(ParticleTypes.CRIT, target.getX(), target.getY(0.6), target.getZ(), 8, 0.2, 0.2, 0.2, 0.2);
        }
    }

    /** What the pole lifted it also sets down. Falling deeper than that still hurts. */
    @SubscribeEvent
    public static void fall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var active = ACTIVE.get(player.getUUID());
            if (active != null && active.lifted) {
                event.setDistance(Math.max(0, event.getDistance() - SAFE_FALL));
            }
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        ACTIVE.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        ACTIVE.clear();
    }
}
