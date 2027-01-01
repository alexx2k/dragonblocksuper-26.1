package com.alex2k.dragonblocksuper.player.resource;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.network.PlayerDataSync;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.flight.Flight;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.alex2k.dragonblocksuper.player.state.PlayerState;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

/**
 * Ki coming back, by itself or while charging. Both restore a share of maximum Ki, so refilling takes about as long at
 * every level. Charging needs a moment to build up, and fighting or being hurt starts that over.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class KiRecovery {
    /** How long charging takes to reach full strength. */
    public static final int FOCUS_TICKS = 12;
    private static final int STEP_TICKS = 5;
    private static final double FLYING_SCALE = 0.35;
    /** Charging stretches a sprint flight by giving back part of what it costs, but never keeps it going by itself. */
    private static final double MOST_OF_SPRINT = 0.7;
    // Enough to hold a form that has been trained a little, not a raw Super Saiyan 2.
    private static final double TRANSFORMED_SCALE = 0.25;

    private KiRecovery() {
    }

    /** Call on the server each tick. */
    public static void tick(ServerPlayer player, PlayerState state) {
        state.advanceCharge();
        if (player.tickCount % STEP_TICKS != 0) {
            return;
        }
        var data = PlayerDataHelper.get(player);
        var attributes = data.getAttributes();
        if (data.getResources().getCurrentKi() >= PlayerStatCalculator.getMaxKi(attributes)) {
            state.collectRecoveredKi(0);
            return;
        }

        boolean flying = Flight.isSpendingKi(player);
        boolean transformed = PlayerForms.isStrained(player);
        // Nothing comes back for free in the air or in a form that takes effort.
        double rate = flying || transformed ? 0 : PlayerStatCalculator.getKiRegen(attributes);
        if (state.isCharging()) {
            double full = PlayerStatCalculator.getChargingKiRegen(attributes)
                    * (flying ? FLYING_SCALE : 1) * (transformed ? TRANSFORMED_SCALE : 1);
            if (flying && player.isSprinting()) {
                full = Math.min(full, MOST_OF_SPRINT
                        * PlayerStatCalculator.getFlightDrain(PlayerStatCalculator.getMaxKi(attributes), true,
                                PlayerStateHelper.kiEffort(player)));
            }
            rate += (full - rate) * Math.min(1.0, (double) state.chargeTicks() / FOCUS_TICKS);
        }
        int gained = state.collectRecoveredKi(rate * STEP_TICKS / 20);
        if (gained > 0) {
            PlayerResourceManager.addKi(data, gained);
            PlayerDataSync.sync(player);
        }
    }

    /** Call when the player does something that breaks their concentration. */
    public static void interrupt(ServerPlayer player) {
        PlayerStateHelper.get(player).restartCharge();
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            interrupt(player);
        }
    }

    @SubscribeEvent
    public static void onHurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getNewDamage() > 0) {
            interrupt(player);
        }
    }
}
