package com.alex2k.dragonblocksuper.player.ability;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ModSounds;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Sneaking, then jumping, goes over the tree tops. The player's own client moves them, and the server softens the landing. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class HighJump {
    private static final SkillSetting POWER = SkillSetting.register(Abilities.HIGH_JUMP, "power", 0.85F, 0, 4);
    /** Blocks that do not hurt when coming down from such a jump. */
    private static final SkillSetting SOFT = SkillSetting.register(Abilities.HIGH_JUMP, "soft_blocks", 16, 0, 1000);
    /** In the air after such a jump. Only the server's own players. */
    private static final Set<UUID> UP = new HashSet<>();

    private HighJump() {
    }

    @SubscribeEvent
    public static void jump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof Player player) || !player.isShiftKeyDown() || player.isPassenger()
                || player.isInWater() || !Abilities.has(player, Abilities.HIGH_JUMP)) {
            return;
        }
        player.setDeltaMovement(player.getDeltaMovement().add(0, POWER.value(), 0));
        if (player instanceof ServerPlayer jumper) {
            UP.add(jumper.getUUID());
            jumper.level().sendParticles(ParticleTypes.POOF, jumper.getX(), jumper.getY() + 0.1, jumper.getZ(), 14, 0.4, 0.05, 0.4, 0.05);
            jumper.level().playSound(null, jumper.blockPosition(), ModSounds.DODGE_STEP.get(), SoundSource.PLAYERS, 1, 0.7F);
        }
    }

    @SubscribeEvent
    public static void fall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && UP.remove(player.getUUID())) {
            event.setDistance(Math.max(0, event.getDistance() - SOFT.value()));
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        UP.remove(event.getEntity().getUUID());
    }
}
