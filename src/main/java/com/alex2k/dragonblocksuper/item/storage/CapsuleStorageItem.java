package com.alex2k.dragonblocksuper.item.storage;

import com.alex2k.dragonblocksuper.menu.CapsuleStorageMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class CapsuleStorageItem extends Item {

    public CapsuleStorageItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(
            Level level,
            Player player,
            InteractionHand hand
    ) {
        ItemStack stack = player.getItemInHand(hand);

        if (player instanceof ServerPlayer serverPlayer) {

            serverPlayer.openMenu(
                    new SimpleMenuProvider(
                            (containerId, playerInventory, openingPlayer) ->
                                    new CapsuleStorageMenu(
                                            containerId,
                                            playerInventory,
                                            new CapsuleStorageContainer(stack)
                                    ),
                            Component.translatable(
                                    "menu.dragonblocksuper.capsule_storage"
                            )
                    )
            );
        }

        return InteractionResult.SUCCESS;
    }
}