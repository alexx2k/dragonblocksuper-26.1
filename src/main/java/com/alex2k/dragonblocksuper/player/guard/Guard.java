package com.alex2k.dragonblocksuper.player.guard;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.network.PlayerDataSync;
import com.alex2k.dragonblocksuper.move.MoveCasting;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.ability.SkillSetting;
import com.alex2k.dragonblocksuper.player.ability.SkillUseEvent;
import com.alex2k.dragonblocksuper.player.data.Journey;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.form.Awakening;
import com.alex2k.dragonblocksuper.player.progression.Feats;
import com.alex2k.dragonblocksuper.player.resource.PlayerResourceManager;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Blocking. While the guard is up, attacks from the front do much less, cost Ki and wear the guard down. Enough of
 * them break it for a while, and it recovers over time. Raised just in time, a hit does nothing and throws the
 * attacker back. The server decides everything; the client reports the held key.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class Guard {
    // Placeholders until balancing.
    /** Percent of the damage that a block keeps off. */
    public static final SkillSetting REDUCTION = SkillSetting.register(Abilities.BLOCK, "reduction", 60, 0, 100);
    public static final SkillSetting BROKEN = SkillSetting.register(Abilities.BLOCK, "broken_ticks", 100, 1, 12000);
    static final int RECOVERY_DELAY_TICKS = 20;
    /** From empty to full. */
    static final int RECOVERY_TICKS_DOWN = 160;
    static final int RECOVERY_TICKS_UP = 480;
    /** Damage the guard can catch before it breaks, as a share of maximum health. */
    private static final SkillSetting STRENGTH = SkillSetting.register(Abilities.BLOCK, "strength", 1, 0.05F, 100);
    static final SkillSetting PERFECT = SkillSetting.register(Abilities.BLOCK, "perfect_ticks", 4, 0, 200);
    /** Share of maximum Ki for blocking a whole guard's worth. */
    public static final SkillSetting KI_COST = SkillSetting.register(Abilities.BLOCK, "ki_cost", 0.25F, 0, 1);
    static final int PERFECT_REST_TICKS = 10;
    private static final double MOVEMENT_PENALTY = -0.5;
    private static final float KNOCKBACK_SCALE = 0.4F;
    private static final double PERFECT_PUSH = 0.7;
    private static final int STAGGER_TICKS = 20;

    private static final Identifier SLOW = Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "guard");

    private Guard() {
    }

    public static GuardMode mode(Player player) {
        return player.getExistingData(ModAttachments.GUARD).orElse(GuardMode.DOWN);
    }

    public static boolean isUp(Player player) {
        return mode(player) == GuardMode.UP;
    }

    /** The client pressed or released the key. */
    public static void setHeld(ServerPlayer player, boolean held) {
        PlayerStateHelper.get(player).guard().setHeld(held);
        tick(player);
    }

    /** Lowers the guard until the key is pressed again. */
    public static void drop(ServerPlayer player) {
        setHeld(player, false);
    }

    /** Call on the server each tick. */
    public static void tick(ServerPlayer player) {
        var state = PlayerStateHelper.get(player).guard();
        long tick = player.level().getGameTime();
        GuardMode previous = mode(player);
        GuardMode next = state.isBroken(tick) ? GuardMode.BROKEN
                : state.isHeld() && canGuard(player) ? GuardMode.UP : GuardMode.DOWN;
        state.recover(tick, capacity(player), next == GuardMode.UP);
        showStrength(player, state);
        if (next == GuardMode.UP && previous != GuardMode.UP
                && NeoForge.EVENT_BUS.post(new SkillUseEvent(player, Abilities.BLOCK)).isCanceled()) {
            state.setHeld(false);
            next = GuardMode.DOWN;
        }
        if (next == previous) {
            return;
        }
        if (next == GuardMode.UP) {
            state.raise(tick);
            PlayerStateHelper.get(player).setCharging(false);
        } else if (previous == GuardMode.UP) {
            state.lower(tick);
        }
        player.setData(ModAttachments.GUARD, next);

        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(SLOW);
            if (next == GuardMode.UP) {
                speed.addTransientModifier(new AttributeModifier(SLOW, MOVEMENT_PENALTY,
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    private static float capacity(ServerPlayer player) {
        return Math.max(1, player.getMaxHealth() * STRENGTH.value());
    }

    private static void showStrength(ServerPlayer player, GuardState state) {
        int percent = state.strengthPercent(capacity(player));
        if (player.getExistingData(ModAttachments.GUARD_STRENGTH).orElse(100) != percent) {
            player.setData(ModAttachments.GUARD_STRENGTH, percent);
        }
    }

    private static boolean canGuard(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !player.isSleeping() && !player.isFallFlying()
                && !Awakening.isRunning(player) && !MoveCasting.isStruggling(player)
                && !player.isUsingItem() && player.getData(ModAttachments.CHARACTER_APPEARANCE).created()
                && Abilities.has(player, Abilities.BLOCK)
                && PlayerDataHelper.get(player).getResources().getCurrentKi() > 0;
    }

    /** Whether the guard is up and facing this attack. Damage without an attacker cannot be blocked. */
    private static boolean covers(ServerPlayer player, DamageSource source) {
        Entity attacker = source.getEntity() != null ? source.getEntity() : source.getDirectEntity();
        Vec3 from = source.getSourcePosition();
        if (!isUp(player) || attacker == null || attacker == player || from == null
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        Vec3 towards = from.subtract(player.position()).multiply(1, 0, 1);
        return towards.lengthSqr() < 0.01
                || towards.dot(Vec3.directionFromRotation(0, player.getYRot())) > 0;
    }

    /** After a dodge had its say, and after form boosts. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void blockPerfectly(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !covers(player, event.getSource())) {
            return;
        }
        var state = PlayerStateHelper.get(player).guard();
        long tick = player.level().getGameTime();
        if (!state.isPerfect(tick)) {
            return;
        }
        event.setCanceled(true);
        state.markPerfect(tick);
        player.setData(ModAttachments.JOURNEY, Journey.of(player).withPerfectBlock());
        Feats.grant(player, "perfect_block");
        play(player, ModSounds.GUARD_PERFECT.get(), 1);
        player.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, front(player).x, front(player).y, front(player).z,
                20, 0.2, 0.25, 0.2, 0.35);

        // Only someone close enough to touch is thrown back.
        if (event.getSource().getDirectEntity() instanceof LivingEntity attacker) {
            attacker.knockback(PERFECT_PUSH, player.getX() - attacker.getX(), player.getZ() - attacker.getZ());
            attacker.hurtMarked = true;
            if (!(attacker instanceof Player)) {
                attacker.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, STAGGER_TICKS, 4, false, false, false));
            }
        }
    }

    /** Runs once per hit that really lands, after armor, so hits lost to hurt immunity cost nothing. */
    @SubscribeEvent
    public static void block(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getNewDamage() <= 0
                || !covers(player, event.getSource())) {
            return;
        }
        var state = PlayerStateHelper.get(player).guard();
        long tick = player.level().getGameTime();
        boolean worn = state.wear(tick, event.getNewDamage(), capacity(player));
        float prevented = event.getNewDamage() * REDUCTION.value() / 100;
        event.setNewDamage(event.getNewDamage() - prevented);
        state.markBlocked(tick);

        var data = PlayerDataHelper.get(player);
        PlayerResourceManager.addKi(data, -PlayerStatCalculator.getGuardCost(prevented, player.getMaxHealth(),
                PlayerStatCalculator.getMaxKi(data.getAttributes()), PlayerStateHelper.kiEffort(player)));
        PlayerDataSync.sync(player);
        if (worn || data.getResources().getCurrentKi() <= 0) {
            state.shatter(tick, capacity(player));
            tick(player);
            play(player, ModSounds.GUARD_BREAK.get(), 1);
        } else {
            showStrength(player, state);
            play(player, ModSounds.GUARD_BLOCK.get(), 0.9F + 0.2F * player.getRandom().nextFloat());
        }
        Vec3 at = front(player);
        player.level().sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 8, 0.2, 0.25, 0.2, 0.15);
    }

    @SubscribeEvent
    public static void softenKnockback(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            event.setStrength(event.getStrength() * knockbackScale(player));
        }
    }

    /** How much of a push from a hit landing right now gets through. */
    public static float knockbackScale(Entity target) {
        if (!(target instanceof ServerPlayer player)) {
            return 1;
        }
        var state = PlayerStateHelper.get(player).guard();
        long tick = player.level().getGameTime();
        return state.perfectAt(tick) ? 0 : state.blockedAt(tick) ? KNOCKBACK_SCALE : 1;
    }

    public static boolean blockedPerfectlyNow(Entity target) {
        return target instanceof ServerPlayer player
                && PlayerStateHelper.get(player).guard().perfectAt(player.level().getGameTime());
    }

    private static Vec3 front(ServerPlayer player) {
        return player.position().add(0, player.getBbHeight() * 0.75, 0)
                .add(Vec3.directionFromRotation(0, player.getYRot()).scale(0.5));
    }

    private static void play(ServerPlayer player, SoundEvent sound, float pitch) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS,
                0.9F, pitch);
    }

    // Both hands are busy. The client already holds these back, this is for one that does not.

    @SubscribeEvent
    public static void noAttack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isUp(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void noItemUse(PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() instanceof ServerPlayer player && isUp(player)) {
            event.setCanceled(true);
        }
    }
}
