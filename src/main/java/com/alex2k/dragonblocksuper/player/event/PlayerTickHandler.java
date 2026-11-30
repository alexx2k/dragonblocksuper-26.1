package com.alex2k.dragonblocksuper.player.event;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.network.PlayerDataSync;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.resource.PlayerResourceManager;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public class PlayerTickHandler {

    private static final DustParticleOptions CHARGING_AURA = new DustParticleOptions(0x3F9DFF, 1.25F);

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {

        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        var state = PlayerStateHelper.get(player);
        if (state.isCharging() && player.isAlive() && player.tickCount % 2 == 0) {
            spawnChargingAura(player);
        }

        if (player.tickCount % 20 != 0) {
            return;
        }

        var data = PlayerDataHelper.get(player);

        // Ki regen and charging
        int regen;
        int maxKi = PlayerStatCalculator.getMaxKi(data.getAttributes());
        int currentKi = data.getResources().getCurrentKi();

        if (state.isCharging() && currentKi < maxKi) {
            regen = PlayerStatCalculator.getChargingKiRegen(data.getAttributes());
        } else {
            regen = PlayerStatCalculator.getKiRegen(data.getAttributes());
        }

        if (currentKi < maxKi) {
            PlayerResourceManager.addKi(data, regen);

            PlayerDataSync.sync(player);
        }
    }

    private static void spawnChargingAura(ServerPlayer player) {
        double rotation = player.tickCount * 0.24;
        double radius = player.getBbWidth() * 0.9;
        double height = player.getBbHeight();

        for (int strand = 0; strand < 3; strand++) {
            double angle = rotation + strand * (2.0 * Math.PI / 3.0);
            player.level().sendParticles(
                    CHARGING_AURA,
                    player.getX() + Math.cos(angle) * radius,
                    player.getY() + height * (0.2 + strand * 0.3),
                    player.getZ() + Math.sin(angle) * radius,
                    1,
                    0.04,
                    0.07,
                    0.04,
                    0.0
            );
        }
    }

}
