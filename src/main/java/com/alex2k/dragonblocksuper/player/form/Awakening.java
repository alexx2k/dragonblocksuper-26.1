package com.alex2k.dragonblocksuper.player.form;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.move.MoveCasting;
import com.alex2k.dragonblocksuper.network.PlayerDataSync;
import com.alex2k.dragonblocksuper.player.aura.AuraState;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.guard.Guard;
import com.alex2k.dragonblocksuper.player.progression.Feats;
import com.alex2k.dragonblocksuper.player.resource.PlayerResourceManager;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.alex2k.dragonblocksuper.player.state.PlayerState;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

/**
 * The first time a player takes on a form, as a short scene. The server runs the clock, keeps them safe and changes
 * them. Clients add the camera and everything there is to see.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class Awakening {
    /** How long the key is held before the scene takes over. */
    public static final int HOLD_TICKS = 20;
    private static final double PUSH_RANGE = 9;

    /** The scene a player is in. Lives on the server and is never saved, so leaving early means seeing it again. */
    public static final class Running {
        private final PlayerForm form;
        private int tick;
        private boolean over;

        private Running(PlayerForm form) {
            this.form = form;
        }
    }

    private Awakening() {
    }

    /** The form breaking out of this player right now, or {@link PlayerForms#BASE}. Known on both sides. */
    public static Identifier of(Player player) {
        return player.getExistingData(ModAttachments.AWAKENING).orElse(PlayerForms.BASE);
    }

    public static boolean isRunning(Player player) {
        return !of(player).equals(PlayerForms.BASE);
    }

    /** Whoever spent time in a form before these scenes existed has had their first time. */
    static boolean isFirst(ServerPlayer player, PlayerForm form) {
        return form.scene() != null && !player.getExistingData(ModAttachments.AWAKENED_FORMS).orElse(List.of()).contains(form.id())
                && PlayerForms.mastery(player, form) == 0;
    }

    static void start(ServerPlayer player, PlayerState state, PlayerForm form) {
        player.stopRiding();
        player.stopUsingItem();
        Guard.drop(player);
        MoveCasting.interrupt(player);
        state.setCharging(false);
        state.setAwakening(new Running(form));
        player.setData(ModAttachments.AWAKENING, form.id());
    }

    static void tick(ServerPlayer player, PlayerState state) {
        var running = state.awakening();
        var scene = running.form.scene();
        int now = running.tick++;
        player.resetFallDistance();
        int pulse = scene.pulses().indexOf(now);
        if (now == 4 || pulse >= 0) {
            play(player, SoundEvents.WARDEN_HEARTBEAT, 1.6F, 0.8F + 0.06F * pulse);
        }
        if (pulse >= 0) {
            float near = (pulse + 1) / (float) scene.pulses().size();
            play(player, ModSounds.AURA_START.get(), 0.4F + 0.6F * near, 0.8F + 0.4F * near);
            if (scene.thunder() && pulse % 2 == 1) {
                play(player, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.25F + 0.35F * near, 0.7F);
            }
        }
        if (scene.grows() && now == scene.turn()) {
            play(player, ModSounds.AURA_TRANSFORM.get(), 1, 0.8F);
            if (scene.thunder()) {
                play(player, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.8F, 1.1F);
            }
        }
        if (now == scene.burst()) {
            burst(player, state, running);
        }
        if (now >= scene.end()) {
            stop(player, state);
        }
    }

    private static void burst(ServerPlayer player, PlayerState state, Running running) {
        var form = running.form;
        running.over = true;
        var awakened = new ArrayList<>(player.getExistingData(ModAttachments.AWAKENED_FORMS).orElse(List.of()));
        awakened.add(form.id());
        player.setData(ModAttachments.AWAKENED_FORMS, List.copyOf(awakened));
        // A second wind, this once. It may come in the middle of a fight that was all but lost.
        player.setHealth(player.getMaxHealth());
        var data = PlayerDataHelper.get(player);
        PlayerResourceManager.setKi(data, PlayerStatCalculator.getMaxKi(data.getAttributes()));
        PlayerDataSync.sync(player);
        Transformations.become(player, state, form);
        play(player, ModSounds.KI_EXPLOSION.get(), 1, 0.7F);
        if (form.scene().thunder()) {
            play(player, SoundEvents.LIGHTNING_BOLT_THUNDER, 1, 0.9F);
        }
        for (var foe : player.level().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(PUSH_RANGE), entity -> entity instanceof Enemy && entity.isAlive())) {
            foe.knockback(1.6, player.getX() - foe.getX(), player.getZ() - foe.getZ());
        }
    }

    /** Gathering until the burst, then at its fiercest. */
    public static AuraState aura(ServerPlayer player, Running running) {
        return AuraState.of(player, running.form, !running.over, running.over);
    }

    /** The player would rather get on with it. Returns whether there was a scene. */
    public static boolean skip(ServerPlayer player) {
        var state = PlayerStateHelper.get(player);
        var running = state.awakening();
        if (running == null) {
            return false;
        }
        if (!running.over) {
            burst(player, state, running);
        }
        stop(player, state);
        return true;
    }

    static void stop(ServerPlayer player, PlayerState state) {
        var running = state.awakening();
        if (running != null) {
            state.setAwakening(null);
            player.setData(ModAttachments.AWAKENING, PlayerForms.BASE);
            if (running.over) {
                // Only now, or its pop-up would cover the scene.
                Feats.grant(player, "transform");
            }
        }
    }

    private static void play(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** They cannot defend themselves, so nothing may touch them either. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void protect(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isRunning(player)
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void noAttack(AttackEntityEvent event) {
        if (isRunning(event.getEntity())) {
            event.setCanceled(true);
        }
    }
}
