package com.alex2k.dragonblocksuper.player.progression;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.TrainingConfig;
import com.alex2k.dragonblocksuper.network.PlayerDataSync;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class TrainingRewards {
    private TrainingRewards() {
    }

    @SubscribeEvent
    public static void onMeleeDamage(LivingDamageEvent.Post event) {
        var source = event.getSource();
        if (event.getNewDamage() <= 0 || !(event.getEntity() instanceof Enemy)
                || !source.is(DamageTypes.PLAYER_ATTACK)
                || !(source.getDirectEntity() instanceof ServerPlayer player)
                || !canTrain(player)) {
            return;
        }
        if (PlayerStateHelper.get(player).tryMeleeTraining(player.level().getGameTime())) {
            award(player, TrainingConfig.TP_PER_MELEE_HIT.get());
        }
    }

    /** @param weight against 1 for a Basic Ki Blast. Each use of a move pays once at most */
    public static void awardMoveHit(ServerPlayer player, float weight) {
        if (canTrain(player)) {
            award(player, Math.round(TrainingConfig.TP_PER_BASIC_KI_BLAST_HIT.get() * weight));
        }
    }

    private static boolean canTrain(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator()
                && player.getData(ModAttachments.CHARACTER_APPEARANCE).created();
    }

    private static void award(ServerPlayer player, int baseReward) {
        int control = PlayerDataHelper.get(player).getAttributes().getControl();
        int reward = PlayerStatCalculator.getTrainingReward(baseReward, control);
        int gained = AttributeProgressionService.awardTrainingPoints(player, reward);
        if (gained > 0) {
            PlayerDataSync.sync(player);
            player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.training_points_gained", gained));
        }
    }
}
