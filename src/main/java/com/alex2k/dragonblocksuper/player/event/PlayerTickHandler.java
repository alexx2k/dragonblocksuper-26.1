package com.alex2k.dragonblocksuper.player.event;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.resource.PlayerResourceManager;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public class PlayerTickHandler {

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {

        var player = event.getEntity();
        if (player.level().isClientSide())  {
            return;
        }

        if (player.tickCount % 20 != 0) {
            return;
        }

        var data = PlayerDataHelper.get(player);
        PlayerResourceManager.addKi(data, PlayerStatCalculator.getKiRegen(data.getAttributes()));

    }

}
