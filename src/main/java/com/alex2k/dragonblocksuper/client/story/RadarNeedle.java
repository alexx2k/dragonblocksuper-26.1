package com.alex2k.dragonblocksuper.client.story;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Which way the radar's needle points, from 0 to 1 as for the vanilla compass. Everyone's radar follows the story of
 * whoever is looking, so another player's reads as theirs would. With nowhere to go it turns slowly.
 */
public record RadarNeedle() implements RangeSelectItemModelProperty {
    public static final MapCodec<RadarNeedle> MAP_CODEC = MapCodec.unit(new RadarNeedle());

    @Override
    public float get(ItemStack stack, @Nullable ClientLevel level, @Nullable ItemOwner owner, int seed) {
        ItemOwner holder = owner == null ? Minecraft.getInstance().player : owner;
        var destination = ClientStory.radarTarget();
        if (holder == null || destination.isEmpty()) {
            return level == null ? 0 : (level.getGameTime() % 80) / 80.0F;
        }
        var target = destination.get().getCenter();
        double angle = Math.atan2(target.z - holder.position().z, target.x - holder.position().x) / (Math.PI * 2);
        float facing = Mth.positiveModulo(holder.getVisualRotationYInDegrees() / 360.0F, 1.0F);
        return Mth.positiveModulo(0.5F - (facing - 0.25F - (float) angle), 1.0F);
    }

    @Override
    public MapCodec<RadarNeedle> type() {
        return MAP_CODEC;
    }
}
