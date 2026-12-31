package com.alex2k.dragonblocksuper.client.capsule;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** How far down the held capsule's button is, for the item model to pick a button position. */
public record CapsulePressProperty() implements RangeSelectItemModelProperty {

    public static final MapCodec<CapsulePressProperty> MAP_CODEC = MapCodec.unit(new CapsulePressProperty());

    @Override
    public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        LivingEntity entity = owner == null ? null : owner.asLivingEntity();
        if (entity == null) {
            return 0;
        }

        var frame = CapsulePressAnimation.frame(entity, CapsulePressAnimation.partialTick());
        // Third person renders a copy of the held stack, so compare by value.
        return frame != null && ItemStack.matches(entity.getItemInHand(frame.hand()), stack) ? frame.push() : 0;
    }

    @Override
    public MapCodec<CapsulePressProperty> type() {
        return MAP_CODEC;
    }
}
