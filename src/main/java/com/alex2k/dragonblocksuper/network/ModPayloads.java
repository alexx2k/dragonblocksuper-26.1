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

        PayloadRegistrar registrar = event.registrar("28");

        registrar.playToClient(AbilityEditsPayload.TYPE, AbilityEditsPayload.STREAM_CODEC);
        registrar.playToClient(StorySyncPayload.TYPE, StorySyncPayload.STREAM_CODEC);
        registrar.playToClient(DialoguePayload.TYPE, DialoguePayload.STREAM_CODEC);
        registrar.playToServer(DialogueClosedPayload.TYPE, DialogueClosedPayload.STREAM_CODEC,
                DialogueClosedPayload::handle);

        registrar.playToServer(JournalPayload.TYPE, JournalPayload.STREAM_CODEC, JournalPayload::handle);
        registrar.playToClient(WishPayload.TYPE, WishPayload.STREAM_CODEC);
        registrar.playToClient(ChapterResultsPayload.TYPE, ChapterResultsPayload.STREAM_CODEC);

        registrar.playToClient(PartyPayload.TYPE, PartyPayload.STREAM_CODEC);
        registrar.playToServer(PartyActionPayload.TYPE, PartyActionPayload.STREAM_CODEC, PartyActionPayload::handle);

        registrar.playToServer(LearnAbilityPayload.TYPE, LearnAbilityPayload.STREAM_CODEC,
                LearnAbilityPayload::handle);
        registrar.playToServer(RaiseSkillPayload.TYPE, RaiseSkillPayload.STREAM_CODEC, RaiseSkillPayload::handle);

        registrar.playToServer(SensePayload.TYPE, SensePayload.STREAM_CODEC, SensePayload::handle);
        registrar.playToClient(SensedPayload.TYPE, SensedPayload.STREAM_CODEC);

        registrar.playToServer(DodgePayload.TYPE, DodgePayload.STREAM_CODEC, DodgePayload::handle);
        registrar.playToClient(DodgeStartPayload.TYPE, DodgeStartPayload.STREAM_CODEC);

        registrar.playToServer(GuardPayload.TYPE, GuardPayload.STREAM_CODEC, GuardPayload::handle);

        registrar.playToServer(PowerControlPayload.TYPE, PowerControlPayload.STREAM_CODEC,
                PowerControlPayload::handle);

        registrar.playToServer(FormSelectionPayload.TYPE, FormSelectionPayload.STREAM_CODEC,
                FormSelectionPayload::handle);
        registrar.playToServer(FormWheelPayload.TYPE, FormWheelPayload.STREAM_CODEC, FormWheelPayload::handle);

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

        registrar.playToServer(FireMovePayload.TYPE, FireMovePayload.STREAM_CODEC, FireMovePayload::handle);
        registrar.playToServer(MoveActionPayload.TYPE, MoveActionPayload.STREAM_CODEC, MoveActionPayload::handle);
        registrar.playToServer(SaveMovePayload.TYPE, SaveMovePayload.STREAM_CODEC, SaveMovePayload::handle);

        registrar.playToClient(FlashPayload.TYPE, FlashPayload.STREAM_CODEC);

        registrar.playToServer(ScanPayload.TYPE, ScanPayload.STREAM_CODEC, ScanPayload::handle);
        registrar.playToClient(PowerReadingPayload.TYPE, PowerReadingPayload.STREAM_CODEC);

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
