package com.alex2k.dragonblocksuper.player.form;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.progression.Feats;
import com.alex2k.dragonblocksuper.player.resource.PlayerResourceManager;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatModifiers;
import com.alex2k.dragonblocksuper.player.state.PlayerState;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class Transformations {
    /** Share of full health that comes back when a form is pushed into a stronger one. */
    public static final float BOOST_HEALTH = 0.3F;
    /** Five minutes before the same form does so again, or switching back and forth would be free healing. */
    public static final int BOOST_WAIT_TICKS = 5 * 60 * 20;

    private Transformations() {}

    public static float damageMultiplier(Player player) {
        return PlayerForms.power(player).damage();
    }

    /** Blows get stronger through the attack damage attribute, so they count wherever it does. */
    @SubscribeEvent
    public static void reduceDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !event.getSource().is(DamageTypeTags.BYPASSES_EFFECTS)
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setAmount(event.getAmount() / PlayerForms.power(player).toughness());
        }
    }

    public static void selectForm(ServerPlayer player, Identifier id) {
        if (!canTransform(player) || !PlayerForms.isUnlocked(player, id)) {
            return;
        }
        if (Awakening.isRunning(player)) {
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
        if (!canTransform(player) || Awakening.isRunning(player)) {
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
        if (Awakening.isFirst(player, form)) {
            // The scene does the waiting.
            ticks = Math.min(ticks, Awakening.HOLD_TICKS);
        }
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
            Awakening.stop(player, state);
            clearActive(player);
            return;
        }
        if (state.awakening() != null) {
            Awakening.tick(player, state);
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
        float drainFraction = form.drain(PlayerForms.seconds(player, form));
        if (currentKi == 0 && drainFraction > 0) {
            clearActive(player);
            show(player, "exhausted");
            return;
        }
        if (state.advanceTransformedTicks() % 20 != 0) {
            return;
        }
        int drain = state.collectFormKi(maxKi(player) * (double) drainFraction * PlayerStateHelper.kiEffort(player));
        if (drain > 0) {
            PlayerResourceManager.consumeKi(player, Math.min(drain, currentKi));
        }
        FormTraining.hold(player, form);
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
        return Math.min(form.masterySeconds(), PlayerForms.seconds(player, form));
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

    private static int activationCost(ServerPlayer player, PlayerForm form) {
        float fraction = form.activation(PlayerForms.seconds(player, form));
        return fraction == 0 ? 0 : Math.max(1, (int) (maxKi(player) * (double) fraction * PlayerStateHelper.kiEffort(player)));
    }

    private static void activate(ServerPlayer player, PlayerState state, PlayerForm form) {
        if (Awakening.isFirst(player, form)) {
            Awakening.start(player, state, form);
            return;
        }
        int cost = activationCost(player, form);
        if (!hasActivationKi(player, form, cost) || (cost > 0 && !PlayerResourceManager.consumeKi(player, cost))) {
            show(player, "low_ki");
            return;
        }
        become(player, state, form);
        Feats.grant(player, "transform");
    }

    static void become(ServerPlayer player, PlayerState state, PlayerForm form) {
        int healed = boost(player, form);
        state.resetTransformedTicks();
        player.setData(ModAttachments.ACTIVE_FORM, form.id());
        PlayerStatModifiers.applyForm(player);
        play(player, ModSounds.AURA_TRANSFORM.get());
        show(player, healed > 0 ? "boosted" : "transformed", label(form), percent(mastery(player, form), form),
                String.format(Locale.ROOT, "%.2f", PlayerForms.power(player).damage()), healed);
    }

    /**
     * Going beyond a form already held gives back some health. Leaving base form never does, nor does returning to a
     * weaker form. Returns the healed share of full health in percent.
     */
    private static int boost(ServerPlayer player, PlayerForm form) {
        var from = PlayerForms.active(player).orElse(null);
        if (from == null || form.damageMultiplier() <= from.damageMultiplier() || player.getHealth() >= player.getMaxHealth()) {
            return 0;
        }
        long now = player.level().getServer().overworld().getGameTime();
        var boosts = player.getExistingData(ModAttachments.FORM_BOOSTS).orElse(Map.of());
        Long last = boosts.get(form.id());
        // A time that lies ahead comes from another world's clock.
        if (last != null && last <= now && now - last < BOOST_WAIT_TICKS) {
            return 0;
        }
        float before = player.getHealth();
        player.heal(player.getMaxHealth() * BOOST_HEALTH);
        float gained = player.getHealth() - before;
        if (gained <= 0) {
            return 0;
        }
        var times = new HashMap<>(boosts);
        times.put(form.id(), now);
        player.setData(ModAttachments.FORM_BOOSTS, Map.copyOf(times));
        return Math.max(1, Math.round(gained / player.getMaxHealth() * 100));
    }

    private static boolean hasActivationKi(ServerPlayer player, PlayerForm form, int cost) {
        return (cost == 0 && form.drain(PlayerForms.seconds(player, form)) == 0) || currentKi(player) > cost;
    }

    public static void descend(ServerPlayer player) {
        var state = PlayerStateHelper.get(player);
        if (state.awakening() != null) {
            return;
        }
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
        PlayerStatModifiers.applyForm(player);
        play(player, ModSounds.AURA_END.get());
        return true;
    }

    private static void play(ServerPlayer player, SoundEvent sound) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, 1, 1);
    }

    private static Component label(PlayerForm form) {
        return Component.translatable(form.translationKey());
    }

    private static void show(ServerPlayer player, String message, Object... arguments) {
        player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.form." + message, arguments));
    }

    public record Charge(PlayerForm form, int totalTicks, int remainingTicks) {}
}
