package com.alex2k.dragonblocksuper.client;

import com.alex2k.dragonblocksuper.client.hud.ClientKiData;
import com.alex2k.dragonblocksuper.network.KiSyncPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class ClientPayloadHandler {

    public static void handleKiSync(
            KiSyncPayload payload,
            IPayloadContext context
    ) {
        ClientKiData.set(
                payload.currentKi(),
                payload.maxKi()
        );
    }
}