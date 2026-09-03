package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public final class KiSync {

    private KiSync() {
    }

    public static void sync(ServerPlayer player) {
        var data = PlayerDataHelper.get(player);

        int currentKi = data.getResources().getCurrentKi();
        int maxKi = PlayerStatCalculator.getMaxKi(data.getAttributes());

        PacketDistributor.sendToPlayer(
                player,
                new KiSyncPayload(currentKi, maxKi)
        );
    }
}