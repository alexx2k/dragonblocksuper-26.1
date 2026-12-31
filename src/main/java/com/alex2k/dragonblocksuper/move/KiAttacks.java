package com.alex2k.dragonblocksuper.move;

import com.alex2k.dragonblocksuper.entity.ki.KiBurstEntity;
import com.alex2k.dragonblocksuper.entity.ki.KiProjectileEntity;
import com.alex2k.dragonblocksuper.entity.ki.KiWaveEntity;
import com.alex2k.dragonblocksuper.player.guard.Guard;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The mod's own attacks. Addon moves can call these too, as often as they like. */
public final class KiAttacks {
    private static final double BLAST_SPEED = 1.5;
    private static final double BOMB_SPEED = 0.8;
    /** Radius of a bomb's explosion for each block of its own radius. */
    private static final float BOMB_SPREAD = 4.0F;

    private KiAttacks() {
    }

    /** A bolt from the hand to wherever the player is looking. */
    public static void blast(MoveRelease release) {
        blast(release, 0, 0);
    }

    /** The same, turned by some degrees, for barrages and spreads. */
    public static void blast(MoveRelease release, float yaw, float pitch) {
        ServerPlayer player = release.player();
        Vec3 look = Vec3.directionFromRotation(player.getXRot() + pitch, player.getYRot() + yaw);
        Vec3 right = Vec3.directionFromRotation(0, player.getYRot() + 90);
        double side = castingArm(player) == HumanoidArm.RIGHT ? 0.32 : -0.32;
        Vec3 from = clear(player, player.getEyePosition().add(look.scale(0.7)).add(right.scale(side)).add(0, -0.22, 0));
        launch(release, KiProjectileEntity.blast(release), from, look, BLAST_SPEED);
        MoveCasting.play(player, SoundEvents.BLAZE_SHOOT, 0.6F, 1.7F);
    }

    /** A slow, heavy ball from overhead that explodes. Blocks are never harmed. */
    public static void bomb(MoveRelease release) {
        ServerPlayer player = release.player();
        Vec3 from = clear(player, player.position().add(0, player.getBbHeight() + 0.45 + release.size(), 0));
        launch(release, KiProjectileEntity.bomb(release, release.size() * BOMB_SPREAD), from,
                player.getLookAngle(), BOMB_SPEED);
        MoveCasting.play(player, SoundEvents.TRIDENT_THROW.value(), 1.0F, 0.6F);
    }

    /** A beam that follows the player's aim for a moment and passes through everything but walls. */
    public static void wave(MoveRelease release) {
        release.player().level().addFreshEntity(KiWaveEntity.of(release));
        MoveCasting.play(release.player(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.2F, 0.6F);
        MoveCasting.play(release.player(), SoundEvents.BEACON_POWER_SELECT, 0.9F, 1.4F);
    }

    /** Energy thrown out from the player's own body in every direction. */
    public static void burst(MoveRelease release) {
        ServerPlayer player = release.player();
        player.level().addFreshEntity(KiBurstEntity.of(player.level(), player, player.getBoundingBox().getCenter(),
                release.size(), release.damage(), release.color(), release.core(), true, release.trainingWeight()));
        MoveCasting.play(player, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.3F, 0.5F);
    }

    /** The free hand throws. With both full it is the off hand, which puts its item away. */
    public static HumanoidArm castingArm(Player player) {
        return player.getMainHandItem().isEmpty() ? player.getMainArm() : player.getMainArm().getOpposite();
    }

    /** Never start on the far side of a wall. */
    private static Vec3 clear(ServerPlayer player, Vec3 wanted) {
        Vec3 eye = player.getEyePosition();
        var hit = player.level().clip(new ClipContext(eye, wanted, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS ? wanted : eye.lerp(hit.getLocation(), 0.8);
    }

    private static void launch(MoveRelease release, KiProjectileEntity projectile, Vec3 from, Vec3 look, double speed) {
        ServerPlayer player = release.player();
        Vec3 eye = player.getEyePosition();
        // Leaves the hand, but arrives where the crosshair points.
        double range = Math.min(release.reach(), 64);
        var wall = player.level().clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        double distance = wall.getLocation().distanceTo(eye);
        var target = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(player.level(), player,
                eye, wall.getLocation(), player.getBoundingBox().expandTowards(look.scale(distance)).inflate(1),
                entity -> canHit(player, entity), 0.3F);
        Vec3 aim = target != null ? target.getLocation() : wall.getLocation();
        Vec3 direction = aim.subtract(from);
        if (direction.lengthSqr() < 2.25 || direction.dot(look) <= 0) {
            direction = look;
        }
        projectile.launch(from, direction.normalize(), speed, (int) Math.ceil(release.reach() / speed));
        player.level().addFreshEntity(projectile);
    }

    /** Who a Ki attack can hurt: living things, except its owner, their pets and mount, and protected players. */
    public static boolean canHit(Entity owner, Entity target) {
        if (!(target instanceof LivingEntity) || !target.isAlive() || target.isSpectator() || target == owner) {
            return false;
        }
        if (owner == null) {
            return true;
        }
        if (target.isPassengerOfSameVehicle(owner)
                || target instanceof OwnableEntity pet && pet.getOwner() == owner) {
            return false;
        }
        return !(owner instanceof Player player && target instanceof Player other) || player.canHarmPlayer(other);
    }

    /** Hurts one target, and pushes it if that worked. Returns whether it was hurt. */
    public static boolean hit(ServerLevel level, Entity attack, Entity owner, Entity target, float damage, Vec3 push) {
        if (damage <= 0 || !target.hurtServer(level, level.damageSources().indirectMagic(attack, owner), damage)) {
            return false;
        }
        Vec3 scaled = push.scale(Guard.knockbackScale(target));
        if (scaled.lengthSqr() > 1.0E-4) {
            target.push(scaled.x, scaled.y, scaled.z);
            target.hurtMarked = true;
        }
        return true;
    }
}
