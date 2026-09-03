package com.alex2k.dragonblocksuper.item.storage;

import com.alex2k.dragonblocksuper.menu.CapsuleStorageMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.function.Consumer;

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

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltip,
            TooltipFlag flag
    ) {
        ItemContainerContents contents = stack.getOrDefault(
                DataComponents.CONTAINER,
                ItemContainerContents.EMPTY
        );

        if (!Minecraft.getInstance().hasShiftDown()) {
            tooltip.accept(
                    Component.literal("Hold Shift to view contents")
                            .withStyle(ChatFormatting.GRAY)
            );

            super.appendHoverText(stack, context, tooltipDisplay, tooltip, flag);
            return;
        }

        if (contents.equals(ItemContainerContents.EMPTY)) {
            tooltip.accept(
                    Component.literal("Empty")
                            .withStyle(ChatFormatting.DARK_GRAY)
            );
        } else {
            for (ItemStackTemplate template : contents.nonEmptyItems()) {

                ItemStack storedStack = template.create();

                tooltip.accept(
                        Component.literal("• ")
                                .append(storedStack.getHoverName())
                                .append(" x" + storedStack.getCount())
                                .withStyle(ChatFormatting.GRAY)
                );
            }
        }

        super.appendHoverText(stack, context, tooltipDisplay, tooltip, flag);
    }
}