package com.alex2k.dragonblocksuper.item.storage;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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

    private final CapsuleSize size;

    public CapsuleStorageItem(Properties properties, CapsuleSize size) {
        super(properties);
        this.size = size;
    }

    public CapsuleSize size() {
        return size;
    }

    @Override
    public InteractionResult use(
            Level level,
            Player player,
            InteractionHand hand
    ) {
        if (player instanceof ServerPlayer serverPlayer) {
            CapsulePress.begin(serverPlayer, hand);
        }

        // No arm swing: the press animation takes its place.
        return InteractionResult.CONSUME;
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

        if (!flag.hasShiftDown()) {
            tooltip.accept(
                    Component.translatable("tooltip.dragonblocksuper.capsule.hold_shift")
                            .withStyle(ChatFormatting.GRAY)
            );

            super.appendHoverText(stack, context, tooltipDisplay, tooltip, flag);
            return;
        }

        if (contents.equals(ItemContainerContents.EMPTY)) {
            tooltip.accept(
                    Component.translatable("tooltip.dragonblocksuper.capsule.empty")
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