package com.alex2k.dragonblocksuper.item;

import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.compat.Accessories;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.Level;

/** Worn on the head. Reads the power level of whoever the wearer looks at. Sneak and use it to change eyes. */
public class ScouterItem extends Item {
    public enum Lens {
        GREEN(0x55F08A), BLUE(0x5CC8FF), RED(0xFF6056), PURPLE(0xC98AFF), YELLOW(0xFFD84A);

        private final int color;

        Lens(int color) {
            this.color = color;
        }

        public int color() {
            return color;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private final Lens lens;

    public ScouterItem(Properties properties, Lens lens) {
        super(properties);
        this.lens = lens;
    }

    static Properties equipment(Properties properties) {
        // No equipment asset: the item's own model is drawn on the head.
        return properties.stacksTo(1).component(DataComponents.EQUIPPABLE,
                Equippable.builder(EquipmentSlot.HEAD).setEquipSound(ModSounds.GADGET_SCOUTER_ON)
                        .setDamageOnHurt(false).build());
    }

    public Lens lens() {
        return lens;
    }

    /** The scouter someone is wearing on their head or in a slot of Curios, or an empty stack. */
    public static ItemStack worn(LivingEntity entity) {
        var head = entity.getItemBySlot(EquipmentSlot.HEAD);
        if (head.getItem() instanceof ScouterItem) {
            return head;
        }
        return Accessories.worn(entity).stream().filter(stack -> stack.getItem() instanceof ScouterItem).findFirst()
                .orElse(ItemStack.EMPTY);
    }

    public static boolean overRightEye(ItemStack stack) {
        return stack.has(ModDataComponents.RIGHT_EYE);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isSecondaryUseActive()) {
            return super.use(level, player, hand);
        }
        if (!level.isClientSide()) {
            var stack = player.getItemInHand(hand);
            boolean right = !overRightEye(stack);
            stack.set(ModDataComponents.RIGHT_EYE, right ? Unit.INSTANCE : null);
            player.sendOverlayMessage(Component.translatable(
                    "message.dragonblocksuper.scouter." + (right ? "right" : "left")));
            level.playSound(null, player.blockPosition(), ModSounds.GADGET_SCOUTER_READ.get(), player.getSoundSource(),
                    0.6F, 1);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.translatable("item.dragonblocksuper.scouter.use").withStyle(ChatFormatting.GRAY));
        lines.accept(Component.translatable("item.dragonblocksuper.scouter.side",
                Component.translatable("item.dragonblocksuper.scouter." + (overRightEye(stack) ? "right" : "left")))
                .withStyle(ChatFormatting.GRAY));
    }
}
