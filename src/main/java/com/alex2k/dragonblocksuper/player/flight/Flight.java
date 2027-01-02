package com.alex2k.dragonblocksuper.player.flight;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.move.MoveCasting;
import com.alex2k.dragonblocksuper.network.PlayerDataSync;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.ability.SkillSetting;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.guard.Guard;
import com.alex2k.dragonblocksuper.player.progression.Feats;
import com.alex2k.dragonblocksuper.player.resource.PlayerResourceManager;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.alex2k.dragonblocksuper.player.state.PlayerState;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import com.alex2k.dragonblocksuper.player.weight.TrainingWeights;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Survival flight. The server grants NeoForge's creative flight attribute while the player has Ki, so vanilla handles
 * the controls and movement, and drains Ki while they are in the air. Vanilla also spares anyone able to fly from fall
 * damage; the client shows that by catching the fall. Creative and spectator are left alone.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class Flight {
    private static final Identifier GRANT = Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "flight");
    /** Ki per second, as a share of a new fighter's maximum. See {@link PlayerStatCalculator#getFlightDrain}. */
    public static final SkillSetting KI_COST = SkillSetting.register(Abilities.FLIGHT, "ki_cost", 0.01F, 0, 1);
    public static final SkillSetting SPRINT_KI_COST = SkillSetting.register(Abilities.FLIGHT, "sprint_ki_cost", 0.025F, 0, 1);
    /** 2 is twice as fast. */
    public static final SkillSetting SPEED = SkillSetting.register(Abilities.FLIGHT, "speed", 1, 0.1F, 5);
    private static final float VANILLA_FLYING_SPEED = 0.05F;

    private Flight() {
    }

    /** Call on the server each tick. */
    public static void tick(ServerPlayer player, PlayerState state) {
        AttributeInstance attribute = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (attribute == null) {
            return;
        }
        var data = PlayerDataHelper.get(player);
        var stats = data.getAttributes();
        int maxKi = PlayerStatCalculator.getMaxKi(stats);
        int ki = data.getResources().getCurrentKi();
        boolean survival = player.isAlive() && player.gameMode.isSurvival();

        if (ki <= 0) {
            state.setFlightExhausted(true);
        } else if (ki >= PlayerStatCalculator.getFlightTakeoffKi(maxKi)) {
            state.setFlightExhausted(false);
        }

        // Flight given by something else (abilities.mayfly) is neither granted nor charged for.
        boolean grant = survival && Abilities.has(player, Abilities.FLIGHT) && !player.getAbilities().mayfly && ki > 0 && !state.isFlightExhausted();
        if (grant) {
            if (!attribute.hasModifier(GRANT)) {
                attribute.addTransientModifier(new AttributeModifier(GRANT, 1, AttributeModifier.Operation.ADD_VALUE));
            }
            if (player.getAbilities().flying) {
                Feats.grant(player, "first_flight");
            }
        } else {
            attribute.removeModifier(GRANT);
            if (survival && !player.mayFly() && player.getAbilities().flying) {
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
                player.resetFallDistance();
                player.setData(ModAttachments.FLIGHT_DRIFT, true);
            }
        }

        updateSpeed(player, state, survival, stats.getAgility());
        drift(player);

        boolean aloft = grant && player.getAbilities().flying;
        if (player.getExistingData(ModAttachments.ALOFT).orElse(false) != aloft) {
            player.setData(ModAttachments.ALOFT, aloft);
        }
        if (aloft) {
            // The way down in flight is not a fall, so it must not count if flight ends in the air.
            player.resetFallDistance();
            drain(player, state, maxKi);
        }

        FlightMode mode = FlightMode.of(player);
        if (player.getData(ModAttachments.FLIGHT) != mode) {
            player.setData(ModAttachments.FLIGHT, mode);
        }
    }

    /** Lets the player down, where flying is against the rules. */
    public static void stop(ServerPlayer player) {
        if (player.getAbilities().flying && !player.isCreative() && !player.isSpectator()) {
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            player.resetFallDistance();
        }
    }

    /** Whether the player is in the air on Ki, which stops passive recovery. */
    public static boolean isSpendingKi(ServerPlayer player) {
        var attribute = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        return attribute != null && attribute.hasModifier(GRANT) && player.getAbilities().flying;
    }

    private static void drain(ServerPlayer player, PlayerState state, int maxKi) {
        float perSecond = PlayerStatCalculator.getFlightDrain(maxKi, player.isSprinting(), PlayerStateHelper.kiEffort(player));
        // Counted per tick, so tapping flight on and off is never free.
        int due = state.addFlightCost(perSecond / 20, player.tickCount % 5 == 0);
        if (due > 0) {
            var data = PlayerDataHelper.get(player);
            PlayerResourceManager.addKi(data, -due);
            PlayerDataSync.sync(player);
        }
    }

    private static void updateSpeed(ServerPlayer player, PlayerState state, boolean survival, int agility) {
        var abilities = player.getAbilities();
        float speed = survival
                ? PlayerStatCalculator.getFlightSpeed(agility) * (Guard.isUp(player) || MoveCasting.holdsBack(player) ? 0.5F : 1.0F)
                * TrainingWeights.speed(player) : VANILLA_FLYING_SPEED;
        if ((survival || state.hasFlightSpeed()) && abilities.getFlyingSpeed() != speed) {
            abilities.setFlyingSpeed(speed);
            player.onUpdateAbilities();
        }
        state.setFlightSpeed(survival);
    }

    /** After running out of Ki in the air, sink slowly until something is underfoot. */
    private static void drift(ServerPlayer player) {
        if (!player.getExistingData(ModAttachments.FLIGHT_DRIFT).orElse(false)) {
            return;
        }
        if (!player.isAlive() || player.onGround() || player.isInWater() || player.isPassenger()
                || player.getAbilities().flying || !player.gameMode.isSurvival()) {
            player.setData(ModAttachments.FLIGHT_DRIFT, false);
            return;
        }
        player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 5, 0, false, false, false));
    }

    /** Whoever left in flight comes back in flight, or sinks slowly if that is no longer possible. */
    @SubscribeEvent
    public static void resume(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !player.getExistingData(ModAttachments.ALOFT).orElse(false) || !player.gameMode.isSurvival()) {
            return;
        }
        var attribute = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        player.resetFallDistance();
        if (attribute == null || !Abilities.has(player, Abilities.FLIGHT)
                || PlayerDataHelper.get(player).getResources().getCurrentKi() <= 0) {
            player.setData(ModAttachments.FLIGHT_DRIFT, true);
            return;
        }
        if (!attribute.hasModifier(GRANT)) {
            attribute.addTransientModifier(new AttributeModifier(GRANT, 1, AttributeModifier.Operation.ADD_VALUE));
        }
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
    }

    /** Vanilla saves flying speed, so hand it back before the player file is written. */
    @SubscribeEvent
    public static void restoreSpeed(PlayerEvent.PlayerLoggedOutEvent event) {
        event.getEntity().getAbilities().setFlyingSpeed(VANILLA_FLYING_SPEED);
    }
}
