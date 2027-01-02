package com.alex2k.dragonblocksuper.player.dodge;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.move.MoveCasting;
import com.alex2k.dragonblocksuper.network.DodgeStartPayload;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.ability.SkillSetting;
import com.alex2k.dragonblocksuper.player.ability.SkillUseEvent;
import com.alex2k.dragonblocksuper.player.combat.HeavyBlow;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.form.Awakening;
import com.alex2k.dragonblocksuper.player.guard.Guard;
import com.alex2k.dragonblocksuper.player.resource.KiRecovery;
import com.alex2k.dragonblocksuper.player.resource.PlayerResourceManager;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * A short burst with a brief window where attacks miss. The server decides whether it happens, what it costs and when
 * attacks miss. The player's own client then moves them, as it does for walking.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class Dodge {
    // Placeholders until balancing.
    public static final SkillSetting COOLDOWN = SkillSetting.register(Abilities.DODGE, "cooldown", 30, 0, 12000);
    /** How long attacks miss. */
    public static final SkillSetting SAFE = SkillSetting.register(Abilities.DODGE, "safe_ticks", 8, 0, 200);
    /** Share of maximum Ki. */
    public static final SkillSetting KI_COST = SkillSetting.register(Abilities.DODGE, "ki_cost", 0.08F, 0, 1);
    public static final int BURST_TICKS = 5;

    private Dodge() {
    }

    public static void request(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || player.isPassenger() || player.isSleeping()
                || player.isFallFlying() || Awakening.isRunning(player)
                || !player.getData(ModAttachments.CHARACTER_APPEARANCE).created()
                || MoveCasting.isStruggling(player) || !Abilities.has(player, Abilities.DODGE)) {
            return;
        }
        if (HeavyBlow.follow(player)) {
            return;
        }
        var state = PlayerStateHelper.get(player).dodge();
        long tick = player.level().getGameTime();
        int maxKi = PlayerStatCalculator.getMaxKi(PlayerDataHelper.get(player).getAttributes());
        int cost = PlayerStatCalculator.getDodgeCost(maxKi, PlayerStateHelper.kiEffort(player));
        if (!state.isReady(tick) || PlayerDataHelper.get(player).getResources().getCurrentKi() < cost
                || NeoForge.EVENT_BUS.post(new SkillUseEvent(player, Abilities.DODGE)).isCanceled()
                || cost > 0 && !PlayerResourceManager.consumeKi(player, cost)) {
            return;
        }
        state.start(tick);
        KiRecovery.interrupt(player);
        Guard.drop(player);
        MoveCasting.interrupt(player);

        // The keys the player is holding, turned to face the way they look. Backward when none are held.
        Vec3 direction = player.getLastClientMoveIntent();
        if (direction.lengthSqr() < 1.0E-4) {
            direction = Vec3.directionFromRotation(0, player.getYRot()).reverse();
        }
        direction = direction.normalize();
        PacketDistributor.sendToPlayer(player,
                new DodgeStartPayload((float) direction.x, (float) direction.z, COOLDOWN.ticks()));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.DODGE_STEP.get(), SoundSource.PLAYERS, 0.8F, 1);
    }

    /** Call on the server each tick. Leaves a trail anyone nearby can see. */
    public static void tick(ServerPlayer player) {
        if (player.isAlive() && PlayerStateHelper.get(player).dodge().isBursting(player.level().getGameTime())) {
            player.level().sendParticles(ParticleTypes.POOF, player.getX(), player.getY() + 0.15, player.getZ(),
                    3, 0.15, 0.05, 0.15, 0.01);
        }
    }

    private static boolean isSafe(ServerPlayer player) {
        return PlayerStateHelper.get(player).dodge().isSafe(player.level().getGameTime());
    }

    /** Attacks by someone or something else. Falls, fire, drowning and commands have no attacker and still hurt. */
    private static boolean canEvade(ServerPlayer player, DamageSource source) {
        var attacker = source.getEntity() != null ? source.getEntity() : source.getDirectEntity();
        return attacker != null && attacker != player && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    private static void showEvade(ServerPlayer player, @Nullable Entity attacker) {
        if (PlayerStateHelper.get(player).dodge().claimEvadeCue()) {
            Afterimage.evaded(player, attacker);
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.DODGE_EVADE.get(), SoundSource.PLAYERS, 1, 1);
            player.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY(0.5), player.getZ(),
                    14, 0.3, 0.45, 0.3, 0.25);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void evadeDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isSafe(player)
                && canEvade(player, event.getSource())) {
            event.setCanceled(true);
            showEvade(player, event.getSource().getEntity());
        }
    }

    /** Projectiles fly on past, so they neither push the player nor vanish. */
    @SubscribeEvent
    public static void evadeProjectile(ProjectileImpactEvent event) {
        if (event.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof ServerPlayer player
                && event.getProjectile().getOwner() != player && isSafe(player)) {
            event.setCanceled(true);
            showEvade(player, event.getProjectile().getOwner());
        }
    }

    // Going on the offensive gives up the safe window, so nobody can strike while untouchable.

    @SubscribeEvent
    public static void endOnAttack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerStateHelper.get(player).dodge().endSafety();
        }
    }

    @SubscribeEvent
    public static void endOnFire(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() && event.getEntity() instanceof Projectile projectile
                && projectile.getOwner() instanceof ServerPlayer player) {
            PlayerStateHelper.get(player).dodge().endSafety();
        }
    }
}
