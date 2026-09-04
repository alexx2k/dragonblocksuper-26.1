package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.player.progression.AttributeProgressionService;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class RedeemAttributePayloadHandler {

    private RedeemAttributePayloadHandler() {
    }

    public static void handle(
            RedeemAttributePayload payload,
            IPayloadContext context
    ) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }

        boolean upgraded =
                AttributeProgressionService.redeemUpgrade(
                        player,
                        payload.attribute()
                );

        if (upgraded) {
            PlayerDataSync.sync(player);
        }
    }
}