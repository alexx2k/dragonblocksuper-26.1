package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.technique.KiTechniqueService;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class UseTechniquePayloadHandler {

    public static void handle(
            UseTechniquePayload payload,
            IPayloadContext context
    ) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }

            KiTechniqueService.useEquippedTechnique(
                    player,
                    payload.slot()
            );
        });
    }
}