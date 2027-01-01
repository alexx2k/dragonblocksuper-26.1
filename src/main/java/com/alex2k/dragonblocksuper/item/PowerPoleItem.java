package com.alex2k.dragonblocksuper.item;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.pole.PowerPole;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.SwingAnimationType;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.UseEffects;
import net.minecraft.world.level.Level;

/** Goku's staff. Long, unbreakable, and it grows when its owner winds up and lets go. See {@link PowerPole}. */
public class PowerPoleItem extends Item {
    private static final float DAMAGE = 5;
    private static final float SPEED = -2.2F;

    public PowerPoleItem(Properties properties) {
        super(properties);
    }

    static Properties staff(Properties properties) {
        return properties.stacksTo(1).fireResistant()
                .component(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder()
                        .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, DAMAGE,
                                AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                        .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, SPEED,
                                AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND).build())
                .component(DataComponents.ATTACK_RANGE, new AttackRange(0, 4.5F, 0, 6, 0.1F, 1))
                .component(DataComponents.SWING_ANIMATION, new SwingAnimation(SwingAnimationType.WHACK, 8))
                .component(DataComponents.USE_EFFECTS, new UseEffects(false, true, 0.6F));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        // Both hands hold it, so the other one cannot be the one that starts.
        if (hand != InteractionHand.MAIN_HAND || player.isPassenger()) {
            return InteractionResult.PASS;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
        if (entity instanceof ServerPlayer player) {
            PowerPole.release(player, getUseDuration(stack, entity) - remaining);
        }
        return false;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    /** Drawn by this mod, in both hands. */
    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.NONE;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> lines, TooltipFlag flag) {
        String key = "item." + DragonBlockSuper.MODID + ".power_pole.";
        lines.accept(Component.translatable(key + "grow", Component.keybind("key.use")).withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable(key + "vault").withStyle(ChatFormatting.GRAY));
    }
}
