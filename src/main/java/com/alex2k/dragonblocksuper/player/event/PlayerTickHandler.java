package com.alex2k.dragonblocksuper.player.event;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.network.PlayerDataSync;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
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

        var player = event.getEntity();
        var state = PlayerStateHelper.get(player);

        if (player.level().isClientSide())  {
            return;
        }

        if (player.tickCount % 20 != 0) {
            return;
        }

        var data = PlayerDataHelper.get(player);

        // Ki regen and charging
        int regen;
        int maxKi = PlayerStatCalculator.getMaxKi(data.getAttributes());
        int currentKi = data.getResources().getCurrentKi();

        if (state.isCharging() && currentKi < maxKi) {
            regen = PlayerStatCalculator.getChargingKiRegen(data.getAttributes());
            // NEXT: charging visuals (Particles, etc)
        } else {
            regen = PlayerStatCalculator.getKiRegen(data.getAttributes());
        }

        if (currentKi < maxKi) {
            PlayerResourceManager.addKi(data, regen);

            if (player instanceof ServerPlayer serverPlayer) {
                PlayerDataSync.sync(serverPlayer);
            }
        }
    }

}
