package com.alex2k.dragonblocksuper.client.gear;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.item.ModDataComponents;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Says what a training weight does, on any item that is one. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class WeightTooltip {
    private static final String KEY = "tooltip.dragonblocksuper.training_weight";

    private WeightTooltip() {
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        var weight = event.getItemStack().get(ModDataComponents.TRAINING_WEIGHT);
        if (weight == null) {
            return;
        }
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(KEY).withStyle(ChatFormatting.GRAY));
        add(lines, "training_points", weight.trainingPoints(), ChatFormatting.BLUE);
        add(lines, "speed", weight.speed(), ChatFormatting.RED);
        add(lines, "damage", weight.damage(), ChatFormatting.RED);
        event.getToolTip().addAll(Math.min(1, event.getToolTip().size()), lines);
    }

    private static void add(List<Component> lines, String about, float share, ChatFormatting color) {
        if (share > 0) {
            lines.add(Component.translatable(KEY + "." + about, Math.round(share * 100)).withStyle(color));
        }
    }
}
