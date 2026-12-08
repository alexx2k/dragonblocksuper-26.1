package com.alex2k.dragonblocksuper.player.progression;

import com.alex2k.dragonblocksuper.TrainingConfig;
import com.alex2k.dragonblocksuper.network.PlayerDataSync;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class ControlTraining {
    private ControlTraining() {
    }

    public static void awardBlastHit(ServerPlayer player) {
        var data = PlayerDataHelper.get(player);
        int previousXp = data.getAttributeProgress().getControlXp();
        int reward = TrainingConfig.CONTROL_XP_PER_BASIC_KI_BLAST_HIT.get();
        int gainedXp = (int) Math.min(reward, (long) Integer.MAX_VALUE - previousXp);
        if (gainedXp == 0) {
            return;
        }

        AttributeProgressionService.addXp(player, AttributeType.CONTROL, gainedXp);
        PlayerDataSync.sync(player);

        int requiredXp = AttributeXpCalculator.getRequiredXp(data.getAttributes().getControl());
        if (previousXp < requiredXp && previousXp + gainedXp >= requiredXp) {
            player.sendOverlayMessage(Component.translatable(
                    "message.dragonblocksuper.control_upgrade_ready",
                    Component.keybind("key.dragonblocksuper.open_character_screen")
            ));
        }
    }
}
