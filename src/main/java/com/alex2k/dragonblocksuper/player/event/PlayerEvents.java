package com.alex2k.dragonblocksuper.player.event;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.network.PlayerDataSync;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.data.Attributes;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerData;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.alex2k.dragonblocksuper.player.resource.PlayerResourceManager;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatModifiers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public class PlayerEvents {

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {

        int level = PlayerDataHelper.get(event.getEntity()).getLevel();
        String race = PlayerDataHelper.get(event.getEntity()).getRace().name();
        Attributes attributes = PlayerDataHelper.get(event.getEntity()).getAttributes();

        /* Logger code to print player data
        DragonBlockSuper.LOGGER.info(
                "{} logged in with DBS level {} and race {}\nStrength:{}\nVitality:{}\nSpirit:{}\nAgility:{}\nControl:{}\nWillpower:{}",
                event.getEntity().getName().getString(),
                level,
                race,
                attributes.getStrength(),
                attributes.getVitality(),
                attributes.getSpirit(),
                attributes.getAgility(),
                attributes.getControl(),
                attributes.getWillpower()
        );
        */

        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            PlayerStatModifiers.apply(serverPlayer);
            PlayerForms.initializeUnlocks(serverPlayer);
            PlayerForms.checkProgressionUnlocks(serverPlayer);
            var resources = PlayerDataHelper.get(serverPlayer);
            PlayerResourceManager.setKi(resources, resources.getResources().getCurrentKi());
            if (serverPlayer.hasData(ModAttachments.CHARACTER_APPEARANCE)) {
                serverPlayer.syncData(ModAttachments.CHARACTER_APPEARANCE);
            } else {
                serverPlayer.getData(ModAttachments.CHARACTER_APPEARANCE);
            }
            Abilities.grantBasics(serverPlayer);
            serverPlayer.syncData(ModAttachments.ABILITIES);
            serverPlayer.syncData(ModAttachments.MOVE_BOOK);
            serverPlayer.syncData(ModAttachments.SKILL_LEVELS);
            serverPlayer.syncData(ModAttachments.IMAGE_LEVELS);
            PlayerDataSync.sync(serverPlayer);
        }
    }

    /** Bare fists hit harder than vanilla's. */
    @SubscribeEvent
    public static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (event.getSlot() == EquipmentSlot.MAINHAND && event.getEntity() instanceof ServerPlayer player) {
            PlayerStatModifiers.applyStrength(player);
        }
    }

    /** Everything kept over death is there by now, which is not certain while the player is being copied. */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerStatModifiers.apply(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        PlayerData oldData = PlayerDataHelper.get(event.getOriginal());
        PlayerData newData = PlayerDataHelper.get(event.getEntity());

        newData.copyFrom(oldData);
        if (event.isWasDeath()) {
            int maxKi = PlayerStatCalculator.getMaxKi(newData.getAttributes());
            newData.getResources().setCurrentKi(maxKi);
        }

        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            PlayerStatModifiers.apply(serverPlayer);
            if (event.isWasDeath()) {
                serverPlayer.setHealth(serverPlayer.getMaxHealth());
            }
            PlayerDataSync.sync(serverPlayer);
        }
    }
}
