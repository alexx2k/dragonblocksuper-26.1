package com.alex2k.dragonblocksuper.client.input;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.network.ChargingPayload;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public class ClientInputHandler {


    private static boolean wasCharging;


        @SubscribeEvent
        public static void onPlayerTick(PlayerTickEvent.Post event) {
            boolean isCharging = ModKeyMappings.CHARGE_KI.isDown();

            if (isCharging != wasCharging) {

                ClientPacketDistributor.sendToServer(
                        new ChargingPayload(isCharging)
                );

                wasCharging = isCharging;
            }

    }
}
