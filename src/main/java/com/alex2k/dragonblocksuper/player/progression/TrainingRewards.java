package com.alex2k.dragonblocksuper.player.progression;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ServerConfig;
import com.alex2k.dragonblocksuper.network.PlayerDataSync;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.form.FormTraining;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import com.alex2k.dragonblocksuper.player.weight.TrainingWeights;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class TrainingRewards {
    private TrainingRewards() {
    }

    /** Health before the blow that is landing right now, as a last hit only counts for what was left. */
    private static float healthBefore;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void beforeDamage(LivingDamageEvent.Pre event) {
        healthBefore = event.getEntity().getHealth();
    }

    @SubscribeEvent
    public static void onMeleeDamage(LivingDamageEvent.Post event) {
        var source = event.getSource();
        if (source.is(DamageTypes.PLAYER_ATTACK) && source.getDirectEntity() instanceof ServerPlayer player) {
            awardDamage(player, event.getEntity(), healthBefore);
        }
    }

    /**
     * Pays for the health a target lost, so a fight is worth the same however it was won.
     *
     * @param before its health before the hit
     */
    public static void awardDamage(ServerPlayer player, LivingEntity target, float before) {
        if (target instanceof Enemy) {
            award(player, before - Math.max(0, target.getHealth()));
        }
    }

    /** @param health the health a feat without damage is worth */
    public static void award(ServerPlayer player, float health) {
        if (health <= 0 || !canTrain(player)) {
            return;
        }
        FormTraining.dealt(player, health);
        int control = PlayerDataHelper.get(player).getAttributes().getControl();
        double reward = ServerConfig.TP_PER_TEN_HEALTH.get() / 10.0 * health
                * (1 + PlayerStatCalculator.getTrainingBonusPercent(control) / 100.0) * TrainingWeights.training(player);
        var state = PlayerStateHelper.get(player);
        int gained = AttributeProgressionService.awardTrainingPoints(player, state.collectTraining(reward));
        if (gained > 0) {
            PlayerDataSync.sync(player);
            player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.training_points_gained",
                    state.recentTraining(gained, player.level().getGameTime())));
        }
    }

    private static boolean canTrain(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator()
                && player.getData(ModAttachments.CHARACTER_APPEARANCE).created();
    }
}
