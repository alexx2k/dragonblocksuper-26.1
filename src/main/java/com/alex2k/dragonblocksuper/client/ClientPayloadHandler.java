package com.alex2k.dragonblocksuper.client;

import com.alex2k.dragonblocksuper.client.data.ClientPlayerData;
import com.alex2k.dragonblocksuper.network.PlayerDataSyncPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import com.alex2k.dragonblocksuper.network.PlayerDataSyncPayload;

public class ClientPayloadHandler {

    public static void handlePlayerDataSync(
            PlayerDataSyncPayload payload,
            IPayloadContext context
    ) {
        ClientPlayerData.set(
                payload.strength(),
                payload.vitality(),
                payload.spirit(),
                payload.agility(),
                payload.control(),
                payload.willpower(),

                payload.strengthXp(),
                payload.vitalityXp(),
                payload.spiritXp(),
                payload.agilityXp(),
                payload.controlXp(),
                payload.willpowerXp(),

                payload.currentKi(),
                payload.maxKi()
        );
    }
}