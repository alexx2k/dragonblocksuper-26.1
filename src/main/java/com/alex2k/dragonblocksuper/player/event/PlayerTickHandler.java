package com.alex2k.dragonblocksuper.player.event;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.move.MoveCasting;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.aura.AuraState;
import com.alex2k.dragonblocksuper.player.dodge.Dodge;
import com.alex2k.dragonblocksuper.player.flight.Flight;
import com.alex2k.dragonblocksuper.player.form.Transformations;
import com.alex2k.dragonblocksuper.player.guard.Guard;
import com.alex2k.dragonblocksuper.player.pole.PowerPole;
import com.alex2k.dragonblocksuper.player.sense.KiSense;
import com.alex2k.dragonblocksuper.player.resource.KiRecovery;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public class PlayerTickHandler {

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {

        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        var state = PlayerStateHelper.get(player);
        Transformations.tick(player, state);
        Flight.tick(player, state);
        Dodge.tick(player);
        Guard.tick(player);
        MoveCasting.tick(player);
        KiSense.tick(player);
        PowerPole.tick(player);
        if (!player.isAlive() || player.isSpectator()) {
            state.setCharging(false);
            AuraState.update(player, state);
            return;
        }
        Abilities.tick(player);
        AuraState.update(player, state);
        KiRecovery.tick(player, state);
    }

}
