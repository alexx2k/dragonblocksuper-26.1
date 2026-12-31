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

        PayloadRegistrar registrar = event.registrar("11");

        registrar.playToServer(PowerControlPayload.TYPE, PowerControlPayload.STREAM_CODEC,
                PowerControlPayload::handle);

        registrar.playToServer(FormSelectionPayload.TYPE, FormSelectionPayload.STREAM_CODEC,
                FormSelectionPayload::handle);

        registrar.playToServer(
                CreateCharacterPayload.TYPE,
                CreateCharacterPayload.STREAM_CODEC,
                CreateCharacterPayload::handle
        );

        registrar.playToServer(
                ChargingPayload.TYPE,
                ChargingPayload.STREAM_CODEC,
                ChargingPayloadHandler::handle
        );
        registrar.playToServer(
                SuperSaiyanPayload.TYPE,
                SuperSaiyanPayload.STREAM_CODEC,
                SuperSaiyanPayload::handle
        );

        registrar.playToServer(
                UseTechniquePayload.TYPE,
                UseTechniquePayload.STREAM_CODEC,
                UseTechniquePayloadHandler::handle
        );

        registrar.playToClient(CapsulePressPayload.TYPE, CapsulePressPayload.STREAM_CODEC);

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
