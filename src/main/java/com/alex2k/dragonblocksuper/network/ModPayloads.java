package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public class ModPayloads {

    @SubscribeEvent
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {

        PayloadRegistrar registrar = event.registrar("1");

        registrar.playToServer(
                ChargingPayload.TYPE,
                ChargingPayload.STREAM_CODEC,
                ChargingPayloadHandler::handle
        );

        registrar.playToServer(
                UseTechniquePayload.TYPE,
                UseTechniquePayload.STREAM_CODEC,
                UseTechniquePayloadHandler::handle
        );

        registrar.playToClient(
                PlayerDataSyncPayload.TYPE,
                PlayerDataSyncPayload.STREAM_CODEC
        );

        registrar.playToServer(
                RedeemAttributePayload.TYPE,
                RedeemAttributePayload.STREAM_CODEC,
                RedeemAttributePayloadHandler::handle
        );
    }
}