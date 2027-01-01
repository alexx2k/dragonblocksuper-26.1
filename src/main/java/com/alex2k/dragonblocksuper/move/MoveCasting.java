package com.alex2k.dragonblocksuper.move;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import com.alex2k.dragonblocksuper.player.data.Journey;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.form.Awakening;
import com.alex2k.dragonblocksuper.player.form.PlayerForm;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.alex2k.dragonblocksuper.player.form.Transformations;
import com.alex2k.dragonblocksuper.player.guard.Guard;
import com.alex2k.dragonblocksuper.player.progression.Feats;
import com.alex2k.dragonblocksuper.player.resource.KiRecovery;
import com.alex2k.dragonblocksuper.player.resource.PlayerResourceManager;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import com.alex2k.dragonblocksuper.player.weight.TrainingWeights;
import com.alex2k.dragonblocksuper.story.entity.Nimbus;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Using moves. The client only reports the fire key going down and up. The server decides which move that is, how far
 * it was charged, what it costs and what it does.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class MoveCasting {
    /** Between any two moves, so switching slots is not a way around cooldowns. */
    private static final int SHORTEST_GAP = 8;
    /** Nobody can stand with a charged bomb forever. */
    private static final int LONGEST_HOLD = 200;
    /** One hit for this share of maximum health breaks a charge. */
    private static final float BREAKING_HIT = 0.15F;
    private static final double CHARGING_SLOW = -0.45;
    private static final double BEAM_SLOW = -0.75;
    private static final int AFTER_STRUGGLE = 25;
    private static final float EFFORT_KEPT = 0.92F;
    private static final float HELD_EFFORT = 0.45F;
    private static final Identifier SLOW = Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "casting");

    /** The server's own record of a use in progress. */
    public static final class Active {
        private Move move;
        private PlayerMove own;
        private MoveRelease release;
        private long since;
        private long nextUse;
        private int serial;
        /** Whether the fire key is down, and how hard its taps push in a struggle, from 0 to 1. */
        private boolean held;
        private float effort;
    }

    private MoveCasting() {
    }

    public static MoveCast cast(Player player) {
        return player.getExistingData(ModAttachments.MOVE_CAST).orElse(MoveCast.NONE);
    }

    public static MoveBook book(Player player) {
        return player.getExistingData(ModAttachments.MOVE_BOOK).orElse(MoveBook.EMPTY);
    }

    public static boolean isCasting(Player player) {
        return cast(player).phase() != MoveCast.Phase.NONE;
    }

    /** A blast is quick enough to throw while running. The rest hold the fighter in place more or less. */
    public static boolean holdsBack(Player player) {
        MoveCast cast = cast(player);
        return cast.phase() == MoveCast.Phase.CHARGING || cast.phase() == MoveCast.Phase.STRUGGLING
                || cast.phase() == MoveCast.Phase.RELEASED && cast.style().keepsGoing();
    }

    public static boolean isStruggling(Player player) {
        return cast(player).phase() == MoveCast.Phase.STRUGGLING;
    }

    /** The player's wave met another. The pose and the slowness stay until that is decided. */
    static void struggle(ServerPlayer player) {
        PlayerStateHelper.get(player).casting().effort = 0.3F;
        show(player, cast(player).in(MoveCast.Phase.STRUGGLING));
    }

    static void struggleEnded(ServerPlayer player) {
        var active = PlayerStateHelper.get(player).casting();
        active.release = null;
        // The last taps must not start another move.
        active.nextUse = player.level().getGameTime() + AFTER_STRUGGLE;
    }

    /** Holding the key pushes as well, but never as hard as tapping it. */
    static float effort(ServerPlayer player) {
        var active = PlayerStateHelper.get(player).casting();
        active.effort *= EFFORT_KEPT;
        return Math.max(active.effort, active.held ? HELD_EFFORT : 0);
    }

    private static void push(ServerPlayer player) {
        var active = PlayerStateHelper.get(player).casting();
        int cost = Math.max(1, Math.round(PlayerStateHelper.kiEffort(player)
                * PlayerStatCalculator.getMaxKi(PlayerDataHelper.get(player).getAttributes()) / 120));
        boolean strong = PlayerResourceManager.consumeKi(player, cost);
        active.effort = Math.min(1, active.effort + (strong ? 0.25F : 0.08F));
    }

    private static boolean canCast(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !player.isSleeping() && !Guard.isUp(player)
                && !Awakening.isRunning(player)
                && !(player.getVehicle() instanceof Nimbus)
                && player.getData(ModAttachments.CHARACTER_APPEARANCE).created();
    }

    /** The fire key went down. */
    public static void press(ServerPlayer player) {
        var active = PlayerStateHelper.get(player).casting();
        long now = player.level().getGameTime();
        active.held = true;
        if (isStruggling(player)) {
            push(player);
            return;
        }
        if (!canCast(player) || active.move != null || now < active.nextUse || holdsBack(player)) {
            return;
        }
        var own = book(player).current().orElse(null);
        var move = own == null ? null : Moves.find(own.move()).orElse(null);
        if (move == null || !Abilities.hasLearned(player, move.id()) || onCooldown(player, move, now)) {
            return;
        }
        var stats = stats(player, move, own);
        float least = stats.chargeTicks() == 0 ? 1 : MoveStats.chargeScale(MoveStats.LEAST_CHARGE);
        if (ki(player) < Math.ceil(stats.kiCost() * least)) {
            player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.move.low_ki",
                    own.displayName()));
            return;
        }
        active.move = move;
        active.own = own;
        active.since = now;
        active.serial++;
        PlayerStateHelper.get(player).setCharging(false);
        PlayerStateHelper.get(player).dodge().endSafety();
        KiRecovery.interrupt(player);
        show(player, new MoveCast(MoveCast.Phase.CHARGING, active.serial, move.style(), stats.chargeTicks(),
                stats.size(), color(player, own), own.core(), own.trim()));
        if (stats.chargeTicks() == 0) {
            release(player);
        } else {
            play(player, ModSounds.KI_CHARGE_START.get(), 0.8F, own.trim().voice().pitch());
        }
    }

    /** The fire key went up. */
    public static void release(ServerPlayer player) {
        var active = PlayerStateHelper.get(player).casting();
        active.held = false;
        if (active.move == null) {
            return;
        }
        if (!canCast(player)) {
            cancel(player);
            return;
        }
        Move move = active.move;
        long now = player.level().getGameTime();
        var stats = stats(player, move, active.own);
        float charge = stats.chargeTicks() == 0 ? 1
                : Math.min(1, (now - active.since) / (float) stats.chargeTicks());
        if (charge < MoveStats.LEAST_CHARGE) {
            cancel(player);
            return;
        }
        // With too little Ki for the full charge, it goes off with what there is.
        int available = ki(player);
        float scale = MoveStats.chargeScale(charge);
        if (stats.kiCost() * scale > available) {
            scale = (float) available / stats.kiCost();
            charge = (scale - 0.4F) / 0.6F;
            if (charge < MoveStats.LEAST_CHARGE - 0.01F) {
                cancel(player);
                return;
            }
        }
        var release = new MoveRelease(player, move, active.own, charge,
                stats.damage() * scale * Transformations.damageMultiplier(player) * TrainingWeights.damage(player),
                stats.size(), stats.reach(),
                color(player, active.own), active.own.core());
        var event = NeoForge.EVENT_BUS.post(new MoveReleaseEvent(release));
        if (event.isCanceled()
                || !PlayerResourceManager.consumeKi(player, Math.min(available, Math.round(stats.kiCost() * scale)))) {
            cancel(player);
            return;
        }
        active.move = null;
        release = event.release();
        active.release = release;
        active.since = now;
        active.nextUse = now + SHORTEST_GAP;
        KiRecovery.interrupt(player);
        PlayerStateHelper.get(player).dodge().endSafety();
        var cooldowns = new HashMap<>(cooldowns(player));
        cooldowns.values().removeIf(cooldown -> cooldown.readyAt() <= now);
        // A beam's cooldown starts once it is over.
        int busy = move.style().keepsGoing() ? move.style().releaseTicks() : 0;
        cooldowns.put(move.id(), new MoveCooldown(now + busy + stats.cooldownTicks(), busy + stats.cooldownTicks()));
        player.setData(ModAttachments.MOVE_COOLDOWNS, Map.copyOf(cooldowns));
        show(player, cast(player).in(MoveCast.Phase.RELEASED));
        player.setData(ModAttachments.JOURNEY, Journey.of(player).withMoveUsed());
        Feats.grant(player, "first_move");
        Abilities.show(player, move.id());
        move.shape().release(release);
    }

    /** Lets the energy go without using it. Costs nothing. */
    public static void cancel(ServerPlayer player) {
        PlayerStateHelper.get(player).casting().move = null;
        PlayerStateHelper.get(player).casting().release = null;
        show(player, cast(player).in(MoveCast.Phase.NONE));
    }

    /** Drops a charge or a beam because the player did something else. */
    public static void interrupt(ServerPlayer player) {
        if (holdsBack(player)) {
            cancel(player);
        }
    }

    /** Call on the server each tick. */
    public static void tick(ServerPlayer player) {
        MoveCast cast = cast(player);
        if (cast.phase() == MoveCast.Phase.NONE) {
            return;
        }
        var active = PlayerStateHelper.get(player).casting();
        long held = player.level().getGameTime() - active.since;
        if (!canCast(player)) {
            cancel(player);
        } else if (cast.phase() == MoveCast.Phase.STRUGGLING) {
            KiRecovery.interrupt(player);
        } else if (cast.phase() == MoveCast.Phase.RELEASED) {
            if (held >= cast.style().releaseTicks()) {
                active.release = null;
                show(player, cast.in(MoveCast.Phase.NONE));
            } else if (held > 0 && active.release != null && cast.style().keepsGoing()) {
                active.release.move().shape().tick(active.release, (int) held);
            }
        } else if (active.move == null || !Abilities.hasLearned(player, active.move.id())) {
            cancel(player);
        } else if (held >= cast.charge() + LONGEST_HOLD) {
            release(player);
        } else {
            KiRecovery.interrupt(player);
            if (held == cast.charge()) {
                play(player, ModSounds.KI_CHARGE_FULL.get(), 0.9F, cast.trim().voice().pitch());
            }
        }
    }

    @SubscribeEvent
    public static void breakCharge(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player
                && cast(player).phase() == MoveCast.Phase.CHARGING
                && event.getNewDamage() >= player.getMaxHealth() * BREAKING_HIT) {
            cancel(player);
            play(player, ModSounds.KI_CHARGE_BREAK.get(), 1, 1);
            player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.move.broken"));
        }
    }

    /** A dazzled creature finds nobody to attack. */
    @SubscribeEvent
    public static void loseSight(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof Player && event.getEntity().hasEffect(MobEffects.BLINDNESS)) {
            event.setCanceled(true);
        }
    }

    private static void show(ServerPlayer player, MoveCast next) {
        if (next.phase() == MoveCast.Phase.NONE) {
            next = MoveCast.NONE;
        }
        if (!next.equals(cast(player))) {
            player.setData(ModAttachments.MOVE_CAST, next);
        }
        var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(SLOW);
            if (holdsBack(player)) {
                speed.addTransientModifier(new AttributeModifier(SLOW,
                        next.phase() == MoveCast.Phase.CHARGING || next.style() != MoveStyle.WAVE
                                ? CHARGING_SLOW : BEAM_SLOW,
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    /** Lets the beam end the pose early when it stops for another reason. */
    public static void beamEnded(ServerPlayer player) {
        MoveCast cast = cast(player);
        if (cast.phase() == MoveCast.Phase.STRUGGLING
                || cast.phase() == MoveCast.Phase.RELEASED && cast.style() == MoveStyle.WAVE) {
            show(player, MoveCast.NONE);
        }
    }

    public static Map<Identifier, MoveCooldown> cooldowns(Player player) {
        return player.getExistingData(ModAttachments.MOVE_COOLDOWNS).orElse(Map.of());
    }

    private static boolean onCooldown(ServerPlayer player, Move move, long now) {
        var cooldown = cooldowns(player).get(move.id());
        return cooldown != null && now < cooldown.readyAt();
    }

    private static MoveStats stats(ServerPlayer player, Move move, PlayerMove own) {
        return MoveStats.of(move, own, PlayerDataHelper.get(player).getAttributes().getWillpower(),
                PlayerStateHelper.get(player).releasePercent() / 100.0F);
    }

    private static int ki(ServerPlayer player) {
        return PlayerDataHelper.get(player).getResources().getCurrentKi();
    }

    /** The flame colour, which can follow the player's aura and so their form. */
    public static int color(Player player, PlayerMove own) {
        return own.color() != PlayerMove.AURA_COLOR ? own.color() & 0xFFFFFF
                : PlayerForms.active(player).map(PlayerForm::auraColor)
                        .orElseGet(() -> player.getExistingData(ModAttachments.CHARACTER_APPEARANCE)
                                .orElse(CharacterAppearance.DEFAULT).auraColor());
    }

    /** A sound in the voice the player chose for their move. */
    static void voice(MoveRelease release, SoundEvent sound, float volume) {
        var voice = release.trim().voice();
        play(release.player(), sound, volume, voice.pitch() * (0.96F + 0.08F * release.player().getRandom().nextFloat()));
        if (voice == MoveTrim.Voice.ELECTRIC) {
            play(release.player(), ModSounds.KI_CRACKLE.get(), volume * 0.8F, 1);
        }
    }

    static void play(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), sound, SoundSource.PLAYERS,
                volume, pitch);
    }
}
