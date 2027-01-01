package com.alex2k.dragonblocksuper.move;

import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.entity.ki.KiBurstEntity;
import com.alex2k.dragonblocksuper.entity.ki.KiProjectileEntity;
import com.alex2k.dragonblocksuper.entity.ki.KiWaveEntity;
import com.alex2k.dragonblocksuper.network.FlashPayload;
import com.alex2k.dragonblocksuper.party.Parties;
import com.alex2k.dragonblocksuper.player.guard.Guard;
import com.alex2k.dragonblocksuper.player.progression.TrainingRewards;
import com.alex2k.dragonblocksuper.story.entity.StoryBoss;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** The mod's own attacks. Addon moves can call these too, as often as they like. */
public final class KiAttacks {
    private static final double BLAST_SPEED = 1.5;
    private static final double BOMB_SPEED = 0.8;
    /** Radius of a bomb's explosion for each block of its own radius. */
    private static final float BOMB_SPREAD = 4.0F;

    static final int BARRAGE_BOLTS = 10;
    /** Ticks between bolts. */
    static final int BARRAGE_GAP = 3;
    /** Degrees from side to side. */
    private static final float BARRAGE_SCATTER = 5;
    private static final double DISC_SPEED = 1.1;
    /** Degrees from the crosshair in which a disc finds someone to follow. */
    private static final double DISC_AIM = 20;
    /** Catching someone in a Solar Flare trains as much as taking this much health. */
    private static final float FLASH_WORTH = 4;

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
        MoveCasting.voice(release, ModSounds.KI_BLAST.get(), 0.8F);
    }

    /** A slow, heavy ball from overhead that explodes. Natural ground breaks for a while. */
    public static void bomb(MoveRelease release) {
        ServerPlayer player = release.player();
        Vec3 from = clear(player, player.position().add(0, player.getBbHeight() + 0.45 + release.size(), 0));
        launch(release, KiProjectileEntity.bomb(release, release.size() * BOMB_SPREAD), from,
                player.getLookAngle(), BOMB_SPEED);
        MoveCasting.voice(release, ModSounds.KI_BOMB_THROW.get(), 1);
    }

    /** A beam that follows the player's aim for a moment and passes through everything but walls. */
    public static void wave(MoveRelease release) {
        release.player().level().addFreshEntity(KiWaveEntity.of(release));
        MoveCasting.voice(release, ModSounds.KI_WAVE_FIRE.get(), 1);
    }

    /** Energy thrown out from the player's own body in every direction. */
    public static void burst(MoveRelease release) {
        ServerPlayer player = release.player();
        player.level().addFreshEntity(KiBurstEntity.of(player.level(), player, player.getBoundingBox().getCenter(),
                release.size(), release.damage(), release.color(), release.core(), true,
                release.trim()));
        MoveCasting.voice(release, ModSounds.KI_BURST.get(), 1);
    }

    /** One bolt of a barrage, from the right hand and the left in turn, a little scattered. */
    public static void barrageBolt(MoveRelease release, int index) {
        ServerPlayer player = release.player();
        var random = player.getRandom();
        Vec3 look = Vec3.directionFromRotation(player.getXRot() + (random.nextFloat() - 0.5F) * BARRAGE_SCATTER,
                player.getYRot() + (random.nextFloat() - 0.5F) * BARRAGE_SCATTER);
        Vec3 right = Vec3.directionFromRotation(0, player.getYRot() + 90);
        Vec3 from = clear(player, player.getEyePosition().add(look.scale(0.7))
                .add(right.scale(index % 2 == 0 ? 0.3 : -0.3)).add(0, -0.25, 0));
        launch(release, KiProjectileEntity.rapid(release, release.damage() / BARRAGE_BOLTS), from, look, BLAST_SPEED);
        MoveCasting.voice(release, ModSounds.KI_BLAST.get(), 0.6F);
    }

    /** A spinning disc that cuts through everyone in its way and curves after whoever was aimed at. */
    public static void disc(MoveRelease release) {
        ServerPlayer player = release.player();
        Vec3 from = clear(player, player.position().add(0, player.getBbHeight() + 0.35, 0));
        var disc = KiProjectileEntity.disc(release, quarry(player, release.reach()));
        launch(release, disc, from, player.getLookAngle(), DISC_SPEED);
        MoveCasting.voice(release, ModSounds.KI_DISC_THROW.get(), 1);
    }

    /** Whoever is nearest to the middle of the player's view. */
    private static LivingEntity quarry(ServerPlayer player, double range) {
        LivingEntity best = null;
        double closest = Math.cos(Math.toRadians(DISC_AIM));
        for (var target : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range),
                target -> canHit(player, target))) {
            Vec3 way = target.getBoundingBox().getCenter().subtract(player.getEyePosition());
            double near = way.normalize().dot(player.getLookAngle());
            if (near > closest && way.lengthSqr() < range * range && player.hasLineOfSight(target)) {
                best = target;
                closest = near;
            }
        }
        return best;
    }

    /** A burst of light. Anyone near who sees it cannot find their target for a while. */
    public static void flash(MoveRelease release) {
        ServerPlayer player = release.player();
        ServerLevel level = player.level();
        Vec3 eyes = player.getEyePosition();
        level.addFreshEntity(KiBurstEntity.of(level, player, eyes.add(player.getLookAngle().scale(0.3)),
                3.2F * release.size(), 0, release.color(), release.core(), false, release.trim()).asGlare());
        MoveCasting.voice(release, ModSounds.KI_FLASH.get(), 1);
        int ticks = flashTicks(release.own().power(), release.charge());
        boolean caught = false;
        for (var target : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(release.reach()),
                target -> canHit(player, target))) {
            Vec3 way = eyes.subtract(target.getEyePosition());
            // Turning away saves you.
            if (way.length() > release.reach() || way.normalize().dot(target.getLookAngle()) < -0.1
                    || !target.hasLineOfSight(player)) {
                continue;
            }
            boolean strong = target instanceof Player || target instanceof StoryBoss;
            int time = strong ? ticks / 2 : ticks;
            target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, time, 0, false, false, true), player);
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, time, strong ? 1 : 3, false, false, true),
                    player);
            if (target instanceof Mob mob) {
                mob.setTarget(null);
                mob.getNavigation().stop();
            }
            if (target instanceof ServerPlayer other) {
                PacketDistributor.sendToPlayer(other, new FlashPayload(release.core(), time));
            }
            caught |= target instanceof Enemy;
        }
        if (caught) {
            TrainingRewards.award(player, FLASH_WORTH * release.charge());
        }
    }

    /** How long a Solar Flare blinds. Fighters who matter shake it off in half the time. */
    public static int flashTicks(int powerLevel, float charge) {
        return Math.round((80 + 8 * powerLevel) * MoveStats.chargeScale(charge));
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
        return !(owner instanceof Player player && target instanceof Player other)
                || player.canHarmPlayer(other) && !Parties.protects(player, other);
    }

    /** Hurts one target, and pushes it if that worked. Returns whether it was hurt. */
    public static boolean hit(ServerLevel level, Entity attack, Entity owner, Entity target, float damage, Vec3 push) {
        float before = target instanceof LivingEntity living ? living.getHealth() : 0;
        if (damage <= 0 || !target.hurtServer(level, level.damageSources().indirectMagic(attack, owner), damage)) {
            return false;
        }
        if (owner instanceof ServerPlayer player && target instanceof LivingEntity living) {
            TrainingRewards.awardDamage(player, living, before);
        }
        Vec3 scaled = push.scale(Guard.knockbackScale(target));
        if (scaled.lengthSqr() > 1.0E-4) {
            target.push(scaled.x, scaled.y, scaled.z);
            target.hurtMarked = true;
        }
        return true;
    }
}
