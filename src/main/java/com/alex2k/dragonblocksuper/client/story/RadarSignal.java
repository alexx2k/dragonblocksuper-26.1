package com.alex2k.dragonblocksuper.client.story;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.item.ModItems;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jspecify.annotations.Nullable;

/** Whether the radar's blip is lit. It blinks, faster the closer the player is, and beeps along when in the hand. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public record RadarSignal() implements ConditionalItemModelProperty {
    public static final MapCodec<RadarSignal> MAP_CODEC = MapCodec.unit(new RadarSignal());
    /** Farther away it blinks without a sound. */
    private static final double HEARD = 160;
    private static final double THERE = 5;

    @Override
    public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner, int seed,
                       ItemDisplayContext context) {
        var player = Minecraft.getInstance().player;
        double distance = distance();
        if (player == null || distance < 0) {
            return false;
        }
        int period = period(distance);
        return player.tickCount % period < period * 2 / 3;
    }

    /** In blocks, or -1 with nowhere to go. */
    private static double distance() {
        var player = Minecraft.getInstance().player;
        return player == null ? -1 : ClientStory.destination().map(at -> Math.sqrt(player.distanceToSqr(at.getX() + 0.5,
                player.getY(), at.getZ() + 0.5))).orElse(-1.0);
    }

    private static int period(double distance) {
        return Math.clamp(6 + Math.round(distance / 5), 8, 40);
    }

    @SubscribeEvent
    public static void beep(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (player == null || minecraft.isPaused() || !player.isHolding(ModItems.DRAGON_RADAR.get())) {
            return;
        }
        double distance = distance();
        if (distance > THERE && distance < HEARD && player.tickCount % (period(distance) * 2) == 0) {
            float near = (float) (1 - distance / HEARD);
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.GADGET_RADAR.get(), 0.9F + near * 0.3F,
                    0.12F + near * 0.15F));
        }
    }

    @Override
    public MapCodec<RadarSignal> type() {
        return MAP_CODEC;
    }
}
