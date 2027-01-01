package com.alex2k.dragonblocksuper.player.combat;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.move.KiAttacks;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.ability.SkillSetting;
import com.alex2k.dragonblocksuper.player.ability.SkillUseEvent;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.guard.Guard;
import com.alex2k.dragonblocksuper.player.resource.KiRecovery;
import com.alex2k.dragonblocksuper.player.resource.PlayerResourceManager;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import com.alex2k.dragonblocksuper.story.entity.StoryBoss;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import com.alex2k.dragonblocksuper.world.BrokenGround;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * A full punch at a sprint sends the target flying. A wall in the way hurts them again. Dodging while they fly brings the
 * attacker to where they are going, for another blow.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class HeavyBlow {
    private static final SkillSetting POWER = SkillSetting.register(Abilities.HEAVY_BLOW, "power", 1.5F, 0.2F, 4);
    private static final SkillSetting COOLDOWN = SkillSetting.register(Abilities.HEAVY_BLOW, "cooldown", 100, 0, 12000);
    /** Share of maximum Ki, for each blow and each time the attacker follows. */
    private static final SkillSetting KI_COST = SkillSetting.register(Abilities.HEAVY_BLOW, "ki_cost", 0.06F, 0, 1);
    /** How often one can follow in a row. */
    private static final SkillSetting FOLLOWS = SkillSetting.register(Abilities.HEAVY_BLOW, "follows", 2, 0, 20);
    /** Part of the blow's damage that a wall does on top. */
    private static final SkillSetting WALL = SkillSetting.register(Abilities.HEAVY_BLOW, "wall_damage", 0.5F, 0, 10);
    private static final int FLIGHT_TICKS = 30;
    private static final int FOLLOW_TICKS = 30;
    private static final double FOLLOW_RANGE = 32;
    /** Anything wider stands its ground, and so does whoever shrugs off most knockback. */
    private static final float WIDEST = 2.2F;
    private static final double FIRMEST = 0.8;

    private static final class Fighter {
        private long blow = -1;
        private LivingEntity aimed;
        private long nextUse;
        private long followUntil;
        private int follows;
        private Flying flying;
    }

    /** Someone on their way through the air. */
    private static final class Flying {
        private final ServerPlayer attacker;
        private final LivingEntity target;
        private final float damage;
        private Vec3 way;
        private int ticks;
        /** Slowed by the attacker, who is already there. */
        private boolean caught;

        private Flying(ServerPlayer attacker, LivingEntity target, float damage) {
            this.attacker = attacker;
            this.target = target;
            this.damage = damage;
        }
    }

    private static final Map<UUID, Fighter> FIGHTERS = new HashMap<>();

    private HeavyBlow() {
    }

    private static Fighter fighter(ServerPlayer player) {
        return FIGHTERS.computeIfAbsent(player.getUUID(), id -> new Fighter());
    }

    private static int cost(ServerPlayer player) {
        return Math.round(KI_COST.value() * PlayerStateHelper.kiEffort(player)
                * PlayerStatCalculator.getMaxKi(PlayerDataHelper.get(player).getAttributes()));
    }

    private static boolean canPay(ServerPlayer player) {
        return PlayerDataHelper.get(player).getResources().getCurrentKi() >= cost(player);
    }

    private static boolean pay(ServerPlayer player) {
        int cost = cost(player);
        KiRecovery.interrupt(player);
        return cost == 0 || PlayerResourceManager.consumeKi(player, cost);
    }

    private static boolean canFly(LivingEntity target) {
        return !(target instanceof StoryBoss) && !(target instanceof StoryNpc) && target.getBbWidth() <= WIDEST
                && target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) < FIRMEST && !target.isPassenger()
                && !(target instanceof ServerPlayer player && Guard.isUp(player));
    }

    /** Before vanilla resets how far the punch was wound up. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void windUp(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getTarget() instanceof LivingEntity target)
                || !Abilities.has(player, Abilities.HEAVY_BLOW) || !player.getMainHandItem().isEmpty()) {
            return;
        }
        var fighter = fighter(player);
        long now = player.level().getGameTime();
        boolean follows = now < fighter.followUntil;
        if ((player.isSprinting() || follows) && (follows || now >= fighter.nextUse)
                && player.getAttackStrengthScale(0.5F) > 0.9F && canFly(target) && KiAttacks.canHit(player, target)
                && canPay(player)) {
            fighter.blow = now;
            fighter.aimed = target;
            fighter.follows = follows ? fighter.follows : 0;
        }
    }

    @SubscribeEvent
    public static void land(LivingDamageEvent.Post event) {
        if (!event.getSource().is(DamageTypes.PLAYER_ATTACK) || !(event.getSource().getDirectEntity() instanceof ServerPlayer player)) {
            return;
        }
        var fighter = FIGHTERS.get(player.getUUID());
        long now = player.level().getGameTime();
        if (fighter == null || fighter.blow != now || fighter.aimed != event.getEntity()) {
            return;
        }
        fighter.blow = -1;
        fighter.aimed = null;
        if (event.getNewDamage() > 0 && event.getEntity().isAlive()
                && !NeoForge.EVENT_BUS.post(new SkillUseEvent(player, Abilities.HEAVY_BLOW)).isCanceled() && pay(player)) {
            // Starts at the end of the tick, after vanilla's own knockback.
            fighter.flying = new Flying(player, event.getEntity(), event.getNewDamage());
            fighter.nextUse = now + COOLDOWN.ticks();
            fighter.followUntil = 0;
            Abilities.show(player, Abilities.HEAVY_BLOW.id());
        }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        for (var fighter : List.copyOf(FIGHTERS.values())) {
            if (fighter.flying != null && !advance(fighter.flying)) {
                fighter.flying = null;
            }
        }
    }

    private static boolean advance(Flying flying) {
        var target = flying.target;
        if (!target.isAlive() || target.isRemoved() || flying.attacker.isRemoved()
                || target.level() != flying.attacker.level()) {
            return false;
        }
        var level = (ServerLevel) target.level();
        if (flying.ticks++ == 0) {
            Vec3 look = flying.attacker.getLookAngle();
            Vec3 flat = look.multiply(1, 0, 1);
            flying.way = (flat.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, flying.attacker.getYRot()) : flat).normalize();
            double strength = POWER.value() * (1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            // Looking up sends them up.
            double up = Mth.clamp(look.y, 0, 0.9);
            push(target, flying.way.scale(strength * (1 - up * 0.6)).add(0, 0.38 + up * 0.9, 0));
            level.playSound(null, target.blockPosition(), ModSounds.KI_IMPACT.get(), SoundSource.PLAYERS, 1, 0.7F);
            level.sendParticles(ParticleTypes.EXPLOSION, target.getX(), target.getY(0.6), target.getZ(), 1, 0, 0, 0, 0);
            if (follows(flying.attacker)) {
                flying.attacker.sendOverlayMessage(Component.translatable("message.dragonblocksuper.heavy_blow.follow",
                        Component.keybind("key.dragonblocksuper.dodge")));
            }
            return true;
        }
        if (flying.caught) {
            return false;
        }
        level.sendParticles(ParticleTypes.POOF, target.getX(), target.getY(0.5), target.getZ(), 2, 0.15, 0.2, 0.15, 0.01);
        // Asked of the world, since a player's own movement is only known to their client.
        if (!level.noCollision(target, target.getBoundingBox().deflate(0.05).move(flying.way.scale(0.7)))
                && flying.ticks > 2) {
            slam(level, flying);
            return false;
        }
        if (target.onGround() && flying.ticks > 5) {
            level.sendParticles(ParticleTypes.POOF, target.getX(), target.getY() + 0.1, target.getZ(), 14, 0.5, 0.05, 0.5, 0.06);
            return false;
        }
        return flying.ticks < FLIGHT_TICKS;
    }

    private static void slam(ServerLevel level, Flying flying) {
        var target = flying.target;
        Vec3 wall = target.getBoundingBox().getCenter().add(flying.way.scale(0.9));
        target.invulnerableTime = 0;
        target.hurtServer(level, level.damageSources().playerAttack(flying.attacker), flying.damage * WALL.value());
        push(target, flying.way.scale(-0.15).add(0, 0.1, 0));
        BrokenGround.crater(level, wall, 2.2F, flying.attacker);
        level.playSound(null, target.blockPosition(), ModSounds.KI_EXPLOSION.get(), SoundSource.PLAYERS, 0.5F, 1.3F);
        level.sendParticles(ParticleTypes.EXPLOSION, wall.x, wall.y, wall.z, 3, 0.4, 0.4, 0.4, 0);
    }

    private static void push(LivingEntity target, Vec3 motion) {
        target.setDeltaMovement(motion);
        target.hurtMarked = true;
    }

    private static boolean follows(ServerPlayer player) {
        return fighter(player).follows < Math.round(FOLLOWS.value()) && canPay(player);
    }

    /** The dodge key, while someone is flying. Returns whether the player went after them instead of dodging. */
    public static boolean follow(ServerPlayer player) {
        var fighter = FIGHTERS.get(player.getUUID());
        var flying = fighter == null ? null : fighter.flying;
        if (flying == null || flying.ticks == 0 || flying.caught || !flying.target.isAlive()
                || flying.target.level() != player.level() || flying.target.distanceTo(player) > FOLLOW_RANGE
                || !follows(player)) {
            return false;
        }
        var target = flying.target;
        var level = player.level();
        Vec3 spot = null;
        // Ahead of them if there is room, or beside them.
        for (double ahead : new double[] {2.2, 1.6, -1.6}) {
            Vec3 wanted = target.position().add(flying.way.scale(ahead));
            // Not on the far side of a wall, which would be a way into places.
            var between = level.clip(new ClipContext(target.getBoundingBox().getCenter(), wanted.add(0, 1, 0),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (between.getType() == HitResult.Type.MISS
                    && level.noCollision(player, player.getBoundingBox().move(wanted.subtract(player.position())))) {
                spot = wanted;
                break;
            }
        }
        if (spot == null || !pay(player)) {
            return false;
        }
        vanish(level, player);
        Vec3 look = target.getEyePosition().subtract(spot.add(0, player.getEyeHeight(), 0));
        player.teleportTo(level, spot.x, spot.y, spot.z, Set.of(), (float) Math.toDegrees(Math.atan2(-look.x, look.z)),
                (float) Math.toDegrees(-Math.atan2(look.y, look.horizontalDistance())), false);
        player.resetFallDistance();
        push(player, new Vec3(0, 0.15, 0));
        push(target, flying.way.scale(0.12).add(0, 0.28, 0));
        target.invulnerableTime = 0;
        vanish(level, player);
        level.playSound(null, player.blockPosition(), ModSounds.DODGE_EVADE.get(), SoundSource.PLAYERS, 1, 1.2F);
        flying.caught = true;
        fighter.follows++;
        fighter.followUntil = level.getGameTime() + FOLLOW_TICKS;
        return true;
    }

    private static void vanish(ServerLevel level, ServerPlayer player) {
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY(0.5), player.getZ(), 16, 0.25, 0.5, 0.25, 0.2);
        level.sendParticles(ParticleTypes.POOF, player.getX(), player.getY(0.4), player.getZ(), 6, 0.2, 0.4, 0.2, 0.02);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        FIGHTERS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        FIGHTERS.clear();
    }
}
