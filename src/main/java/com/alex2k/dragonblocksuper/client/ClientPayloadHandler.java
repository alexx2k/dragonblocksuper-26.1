package com.alex2k.dragonblocksuper.client;

import com.alex2k.dragonblocksuper.client.data.ClientPlayerData;
import com.alex2k.dragonblocksuper.network.PlayerDataSyncPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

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

                payload.trainingPoints(),
                payload.race(),

                payload.currentKi(),
                payload.maxKi(),
                payload.releasePercent(),
                payload.maxReleasePercent()
        );
    }
}