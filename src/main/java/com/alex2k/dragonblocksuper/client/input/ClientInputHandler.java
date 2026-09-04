package com.alex2k.dragonblocksuper.client.input;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.screen.CharacterScreen;
import com.alex2k.dragonblocksuper.network.ChargingPayload;
import com.alex2k.dragonblocksuper.network.UseTechniquePayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

@EventBusSubscriber(
        modid = DragonBlockSuper.MODID,
        value = Dist.CLIENT
)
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

            while (ModKeyMappings.USE_TECHNIQUE_1.consumeClick()) {
                ClientPacketDistributor.sendToServer(
                        new UseTechniquePayload(0)
                );
            }

            while (ModKeyMappings.OPEN_CHARACTER_SCREEN.consumeClick()) {

                Minecraft minecraft = Minecraft.getInstance();

                minecraft.setScreen(
                        new CharacterScreen()
                );
            }



    }
}
