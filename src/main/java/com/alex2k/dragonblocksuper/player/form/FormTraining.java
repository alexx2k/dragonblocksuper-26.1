package com.alex2k.dragonblocksuper.player.form;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatModifiers;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import com.alex2k.dragonblocksuper.story.entity.StoryBoss;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.jspecify.annotations.Nullable;

/**
 * How a form is learned: by fighting in it. Everything counts in seconds of a fight. Every blow adds some, and holding a
 * form in peace is worth little, so short bursts in real fights get further than standing still.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class FormTraining {
    /** For each point of health taken from a hostile mob, a story boss or a sparring partner. */
    public static final double PER_HEALTH_DEALT = 1;
    /** For each point of health lost to one. Holding on through a beating teaches the most. */
    public static final double PER_HEALTH_LOST = 2;
    /** What a second without a fight is worth. */
    public static final double AT_REST = 0.25;
    /** A fight goes on for this long after the last blow. */
    public static final int FIGHT_TICKS = 100;
    /** How often progress is shown, in percent. */
    private static final int SHOWN_STEP = 5;

    private FormTraining() {
    }

    private static boolean isFoe(@Nullable Entity entity) {
        return entity instanceof Enemy || entity instanceof StoryBoss || entity instanceof StoryNpc;
    }

    /** The player took health from a hostile mob, a story boss or a sparring partner. */
    public static void dealt(ServerPlayer player, float health) {
        blow(player, health * PER_HEALTH_DEALT);
    }

    @SubscribeEvent
    public static void onHurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && isFoe(event.getSource().getEntity())) {
            blow(player, event.getNewDamage() * PER_HEALTH_LOST);
        }
    }

    private static void blow(ServerPlayer player, double seconds) {
        if (seconds > 0) {
            PlayerStateHelper.get(player).setLastBlow(player.level().getGameTime());
            PlayerForms.active(player).ifPresent(form -> train(player, form, seconds));
        }
    }

    /** Another second in the form has passed. */
    static void hold(ServerPlayer player, PlayerForm form) {
        long since = player.level().getGameTime() - PlayerStateHelper.get(player).lastBlow();
        train(player, form, since >= 0 && since <= FIGHT_TICKS ? 1 : AT_REST);
    }

    private static void train(ServerPlayer player, PlayerForm form, double amount) {
        int before = PlayerForms.seconds(player, form);
        if (before >= form.trainingSeconds()) {
            return;
        }
        int gained = PlayerStateHelper.get(player).collectFormTraining(amount);
        if (gained == 0) {
            return;
        }
        int after = Math.min(form.trainingSeconds(), before + gained);
        var levels = new HashMap<>(player.getExistingData(ModAttachments.FORM_MASTERY).orElse(Map.of()));
        levels.put(form.id(), after);
        player.setData(ModAttachments.FORM_MASTERY, Map.copyOf(levels));
        if (before < form.masterySeconds()) {
            PlayerStatModifiers.applyForm(player);
        }
        if (PlayerForms.opensNext(form, before, after)) {
            PlayerForms.checkProgressionUnlocks(player);
        }
        announce(player, form, before, after);
    }

    private static void announce(ServerPlayer player, PlayerForm form, int before, int after) {
        var name = Component.translatable(form.translationKey());
        // These two go to the chat, as the next blow would replace them above the hotbar.
        if (before < form.masterySeconds() && after >= form.masterySeconds()) {
            player.sendSystemMessage(message("mastered", name));
        }
        if (form.control(after) >= 1) {
            player.sendSystemMessage(message("controlled", name));
        } else if (PlayerStateHelper.get(player).transformationCharge() == null) {
            boolean mastered = after >= form.masterySeconds();
            int now = percent(form, after, mastered);
            if (now / SHOWN_STEP > percent(form, before, mastered) / SHOWN_STEP) {
                player.sendOverlayMessage(message(mastered ? "controlling" : "active", name, now));
            }
        }
    }

    private static int percent(PlayerForm form, int seconds, boolean mastered) {
        return (int) (mastered ? form.control(seconds) * 100 : seconds * 100L / form.masterySeconds());
    }

    private static Component message(String key, Object... arguments) {
        return Component.translatable("message.dragonblocksuper.form." + key, arguments);
    }
}
