package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.guard.Guard;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class ChargingPayloadHandler {

    public static void handle(
            ChargingPayload payload,
            IPayloadContext context
    ) {

        var player = context.player();

        var state = PlayerStateHelper.get(player);

        state.setCharging(payload.charging() && player.isAlive() && !player.isSpectator() && !Guard.isUp(player)
                && player.getData(ModAttachments.CHARACTER_APPEARANCE).created());
    }
}