package com.alex2k.dragonblocksuper.player.event;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.data.PlayerData;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public class PlayerEvents {

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        int level = PlayerDataHelper.getLevel(event.getEntity());
        String race = PlayerDataHelper.get(event.getEntity()).getRace().name();

        DragonBlockSuper.LOGGER.info(
                "{} logged in with DBS level {} and race {}",
                event.getEntity().getName().getString(),
                level,
                race
        );
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        PlayerData oldData = PlayerDataHelper.get(event.getOriginal());
        PlayerData newData = PlayerDataHelper.get(event.getEntity());

        newData.setLevel(oldData.getLevel());
        newData.setRace(oldData.getRace());
    }
}