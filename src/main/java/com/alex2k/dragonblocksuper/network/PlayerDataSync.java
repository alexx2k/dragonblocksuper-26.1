package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public final class PlayerDataSync {

    private PlayerDataSync() {
    }

    public static void sync(ServerPlayer player) {

        var data = PlayerDataHelper.get(player);
        var attributes = data.getAttributes();
        var progress = data.getAttributeProgress();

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

                        progress.getStrengthXp(),
                        progress.getVitalityXp(),
                        progress.getSpiritXp(),
                        progress.getAgilityXp(),
                        progress.getControlXp(),
                        progress.getWillpowerXp(),

                        currentKi,
                        maxKi
                )
        );
    }
}