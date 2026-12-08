package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public final class PlayerDataSync {

    private PlayerDataSync() {
    }

    public static void sync(ServerPlayer player) {

        var data = PlayerDataHelper.get(player);
        var attributes = data.getAttributes();

        int currentKi = data.getResources().getCurrentKi();
        int maxKi = PlayerStatCalculator.getMaxKi(attributes);

        PacketDistributor.sendToPlayer(
                player,
                new PlayerDataSyncPayload(
                        attributes.getStrength(),
                        attributes.getVitality(),
                        attributes.getSpirit(),
                        attributes.getAgility(),
                        attributes.getControl(),
                        attributes.getWillpower(),

                        data.getTrainingPoints(),
                        data.getRace(),

                        currentKi,
                        maxKi,
                        PlayerStateHelper.get(player).releasePercent(),
                        PlayerStatCalculator.getMaxReleasePercent(attributes.getControl())
                )
        );
    }
}