package com.alex2k.dragonblocksuper.player.event;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.network.PlayerDataSync;
import com.alex2k.dragonblocksuper.player.aura.AuraState;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.alex2k.dragonblocksuper.player.form.Transformations;
import com.alex2k.dragonblocksuper.player.resource.PlayerResourceManager;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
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
        if (!player.isAlive() || player.isSpectator()) {
            state.setCharging(false);
            AuraState.update(player, state);
            return;
        }
        var active = PlayerForms.active(player);
        AuraState.update(player, state);

        if (player.tickCount % 20 != 0) {
            return;
        }

        var data = PlayerDataHelper.get(player);

        var attributes = data.getAttributes();

        if (active.isEmpty() && data.getResources().getCurrentKi() < PlayerStatCalculator.getMaxKi(attributes)) {
            int regen = state.isCharging()
                    ? PlayerStatCalculator.getChargingKiRegen(attributes)
                    : PlayerStatCalculator.getKiRegen(attributes);
            PlayerResourceManager.addKi(data, regen);

            PlayerDataSync.sync(player);
        }
    }

}
