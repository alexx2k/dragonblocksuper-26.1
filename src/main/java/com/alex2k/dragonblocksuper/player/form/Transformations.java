package com.alex2k.dragonblocksuper.player.form;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.resource.PlayerResourceManager;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.alex2k.dragonblocksuper.player.state.PlayerState;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class Transformations {
    private Transformations() {}

    public static float damageMultiplier(Player player) {
        return PlayerForms.active(player).map(PlayerForm::damageMultiplier).orElse(1F);
    }

    @SubscribeEvent
    public static void boostMeleeDamage(LivingIncomingDamageEvent event) {
        var source = event.getSource();
        if (source.is(DamageTypes.PLAYER_ATTACK) && source.getDirectEntity() instanceof ServerPlayer attacker) {
            event.setAmount(event.getAmount() * damageMultiplier(attacker));
        }
    }

    public static void selectForm(ServerPlayer player, Identifier id) {
        if (!canTransform(player) || !PlayerForms.isUnlocked(player, id)) {
            return;
        }
        PlayerForms.find(id).ifPresent(form -> {
            player.setData(ModAttachments.SELECTED_FORM, form.id());
            player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.form.selected", label(form)));
        });
    }

    public static void handleShortcut(ServerPlayer player, boolean pressed) {
        var state = PlayerStateHelper.get(player);
        if (!pressed) {
            if (state.transformationCharge() != null) {
                state.setTransformationCharge(null);
                show(player, "cancelled");
            }
            return;
        }
        if (!canTransform(player)) {
            return;
        }
        var selected = PlayerForms.selected(player).orElse(null);
        if (selected == null) {
            show(player, "none_unlocked");
        } else if (PlayerForms.active(player).filter(selected::equals).isEmpty()) {
            begin(player, selected);
        }
    }

    private static void begin(ServerPlayer player, PlayerForm form) {
        if (!canUse(player, form)) {
            show(player, "unavailable", label(form));
            return;
        }
        var state = PlayerStateHelper.get(player);
        if (state.transformationCharge() != null && state.transformationCharge().form().equals(form)) {
            return;
        }
        if (!hasActivationKi(player, form, activationCost(player, form))) {
            show(player, "low_ki");
            return;
        }
        int remainingMastery = form.masterySeconds() - mastery(player, form);
        int ticks = (int) Math.ceil((double) form.initialChargeTicks() * remainingMastery / form.masterySeconds());
        if (ticks == 0) {
            state.setTransformationCharge(null);
            activate(player, state, form);
        } else {
            state.setTransformationCharge(new Charge(form, ticks, ticks));
            show(player, "charging", label(form), 0);
        }
    }

    public static void tick(ServerPlayer player, PlayerState state) {
        if (!canTransform(player)) {
            state.setTransformationCharge(null);
            clearActive(player);
            return;
        }

        var active = PlayerForms.active(player).orElse(null);
        if (active != null && !canUse(player, active)) {
            clearActive(player);
            active = null;
        }
        if (active != null) {
            sustain(player, state, active);
        }

        var charge = state.transformationCharge();
        if (charge == null) {
            return;
        }
        if (!canUse(player, charge.form())) {
            state.setTransformationCharge(null);
            show(player, "cancelled");
            return;
        }

        int remaining = charge.remainingTicks() - 1;
        if (remaining == 0) {
            state.setTransformationCharge(null);
            activate(player, state, charge.form());
        } else {
            state.setTransformationCharge(new Charge(charge.form(), charge.totalTicks(), remaining));
            if (remaining % 5 == 0) {
                show(player, "charging", label(charge.form()), (charge.totalTicks() - remaining) * 100L / charge.totalTicks());
            }
        }
    }

    private static void sustain(ServerPlayer player, PlayerState state, PlayerForm form) {
        int currentKi = currentKi(player);
        int mastery = mastery(player, form);
        float progress = mastery / (float) form.masterySeconds();
        float drainFraction = form.initialDrainFraction()
                + (form.masteredDrainFraction() - form.initialDrainFraction()) * progress;
        if (currentKi == 0 && drainFraction > 0) {
            clearActive(player);
            show(player, "exhausted");
            return;
        }
        if (state.advanceTransformedTicks() % 20 != 0) {
            return;
        }
        int drain = kiCost(maxKi(player), drainFraction);
        if (drain > 0) {
            PlayerResourceManager.consumeKi(player, Math.min(drain, currentKi));
        }
        if (mastery < form.masterySeconds()) {
            mastery++;
            var levels = new HashMap<>(player.getExistingData(ModAttachments.FORM_MASTERY).orElse(Map.of()));
            levels.put(form.id(), mastery);
            player.setData(ModAttachments.FORM_MASTERY, Map.copyOf(levels));
            if (form.equals(PlayerForms.SUPER_SAIYAN) && mastery == PlayerForms.SUPER_SAIYAN_SECONDS_FOR_NEXT_FORM) {
                PlayerForms.checkProgressionUnlocks(player);
            }
            if (state.transformationCharge() == null) {
                if (mastery == form.masterySeconds()) {
                    show(player, "mastered", label(form));
                } else if (mastery % 10 == 0) {
                    show(player, "active", label(form), percent(mastery, form));
                }
            }
        }
        if (drain > 0 && currentKi <= drain) {
            clearActive(player);
            show(player, "exhausted");
        }
    }

    private static boolean canTransform(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator();
    }

    private static boolean canUse(ServerPlayer player, PlayerForm form) {
        return PlayerForms.isUnlocked(player, form.id()) && form.canUse().test(player);
    }

    private static int mastery(ServerPlayer player, PlayerForm form) {
        return Math.min(form.masterySeconds(),
                player.getExistingData(ModAttachments.FORM_MASTERY).orElse(Map.of()).getOrDefault(form.id(), 0));
    }

    private static int percent(int mastery, PlayerForm form) {
        return (int) (mastery * 100L / form.masterySeconds());
    }

    private static int maxKi(ServerPlayer player) {
        return PlayerStatCalculator.getMaxKi(PlayerDataHelper.get(player).getAttributes());
    }

    private static int currentKi(ServerPlayer player) {
        return PlayerDataHelper.get(player).getResources().getCurrentKi();
    }

    private static int kiCost(int maxKi, float fraction) {
        return fraction == 0 ? 0 : Math.max(1, Math.round(maxKi * fraction));
    }

    private static int activationCost(ServerPlayer player, PlayerForm form) {
        float fraction = form.activationKiFraction();
        return fraction == 0 ? 0 : Math.max(1, (int) (maxKi(player) * (double) fraction));
    }

    private static void activate(ServerPlayer player, PlayerState state, PlayerForm form) {
        int cost = activationCost(player, form);
        if (!hasActivationKi(player, form, cost) || (cost > 0 && !PlayerResourceManager.consumeKi(player, cost))) {
            show(player, "low_ki");
            return;
        }
        state.resetTransformedTicks();
        player.setData(ModAttachments.ACTIVE_FORM, form.id());
        show(player, "active", label(form), percent(mastery(player, form), form));
    }

    private static boolean hasActivationKi(ServerPlayer player, PlayerForm form, int cost) {
        return (cost == 0 && form.initialDrainFraction() == 0) || currentKi(player) > cost;
    }

    public static void descend(ServerPlayer player) {
        var state = PlayerStateHelper.get(player);
        boolean wasCharging = state.transformationCharge() != null;
        state.setTransformationCharge(null);
        if (clearActive(player)) {
            show(player, "reverted");
        } else if (wasCharging) {
            show(player, "cancelled");
        }
    }

    private static boolean clearActive(ServerPlayer player) {
        if (PlayerForms.active(player).isEmpty()) {
            return false;
        }
        player.setData(ModAttachments.ACTIVE_FORM, PlayerForms.BASE);
        return true;
    }

    private static Component label(PlayerForm form) {
        return Component.translatable(form.translationKey());
    }

    private static void show(ServerPlayer player, String message, Object... arguments) {
        player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.form." + message, arguments));
    }

    public record Charge(PlayerForm form, int totalTicks, int remainingTicks) {}
}
