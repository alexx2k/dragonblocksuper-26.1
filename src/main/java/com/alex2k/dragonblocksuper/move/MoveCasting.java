package com.alex2k.dragonblocksuper.move;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.form.PlayerForm;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.alex2k.dragonblocksuper.player.form.Transformations;
import com.alex2k.dragonblocksuper.player.guard.Guard;
import com.alex2k.dragonblocksuper.player.resource.KiRecovery;
import com.alex2k.dragonblocksuper.player.resource.PlayerResourceManager;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import com.alex2k.dragonblocksuper.story.entity.Nimbus;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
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
    private static final Identifier SLOW = Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "casting");

    /** The server's own record of a use in progress. */
    public static final class Active {
        private Move move;
        private PlayerMove own;
        private long since;
        private long nextUse;
        private int serial;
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
        return cast.phase() == MoveCast.Phase.CHARGING
                || cast.phase() == MoveCast.Phase.RELEASED && cast.style() == MoveStyle.WAVE;
    }

    private static boolean canCast(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !player.isSleeping() && !Guard.isUp(player)
                && !(player.getVehicle() instanceof Nimbus)
                && player.getData(ModAttachments.CHARACTER_APPEARANCE).created();
    }

    /** The fire key went down. */
    public static void press(ServerPlayer player) {
        var active = PlayerStateHelper.get(player).casting();
        long now = player.level().getGameTime();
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
                stats.size(), color(player, own), own.core()));
        if (stats.chargeTicks() == 0) {
            release(player);
        } else {
            play(player, SoundEvents.BEACON_ACTIVATE, 0.6F, 1.5F);
        }
    }

    /** The fire key went up. */
    public static void release(ServerPlayer player) {
        var active = PlayerStateHelper.get(player).casting();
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
        var release = new MoveRelease(player, move, charge,
                stats.damage() * scale * Transformations.damageMultiplier(player), stats.size(), stats.reach(),
                color(player, active.own), active.own.core());
        if (NeoForge.EVENT_BUS.post(new MoveReleaseEvent(release)).isCanceled()
                || !PlayerResourceManager.consumeKi(player, Math.min(available, Math.round(stats.kiCost() * scale)))) {
            cancel(player);
            return;
        }
        active.move = null;
        active.since = now;
        active.nextUse = now + SHORTEST_GAP;
        KiRecovery.interrupt(player);
        PlayerStateHelper.get(player).dodge().endSafety();
        var cooldowns = new HashMap<>(cooldowns(player));
        cooldowns.values().removeIf(cooldown -> cooldown.readyAt() <= now);
        // A beam's cooldown starts once it is over.
        int busy = move.style() == MoveStyle.WAVE ? MoveStyle.WAVE.releaseTicks() : 0;
        cooldowns.put(move.id(), new MoveCooldown(now + busy + stats.cooldownTicks(), busy + stats.cooldownTicks()));
        player.setData(ModAttachments.MOVE_COOLDOWNS, Map.copyOf(cooldowns));
        show(player, cast(player).in(MoveCast.Phase.RELEASED));
        move.shape().release(release);
    }

    /** Lets the energy go without using it. Costs nothing. */
    public static void cancel(ServerPlayer player) {
        PlayerStateHelper.get(player).casting().move = null;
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
        } else if (cast.phase() == MoveCast.Phase.RELEASED) {
            if (held >= cast.style().releaseTicks()) {
                show(player, cast.in(MoveCast.Phase.NONE));
            }
        } else if (active.move == null || !Abilities.hasLearned(player, active.move.id())) {
            cancel(player);
        } else if (held >= cast.charge() + LONGEST_HOLD) {
            release(player);
        } else {
            KiRecovery.interrupt(player);
            if (held == cast.charge()) {
                play(player, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 1.6F);
            } else if (held < cast.charge() && held % 8 == 4) {
                play(player, SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, 0.7F + 0.8F * held / cast.charge());
            }
        }
    }

    @SubscribeEvent
    public static void breakCharge(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player
                && cast(player).phase() == MoveCast.Phase.CHARGING
                && event.getNewDamage() >= player.getMaxHealth() * BREAKING_HIT) {
            cancel(player);
            play(player, SoundEvents.FIRE_EXTINGUISH, 0.5F, 1.4F);
            player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.move.broken"));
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
                        next.phase() == MoveCast.Phase.CHARGING ? CHARGING_SLOW : BEAM_SLOW,
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    /** Lets the beam end the pose early when it stops for another reason. */
    public static void beamEnded(ServerPlayer player) {
        MoveCast cast = cast(player);
        if (cast.phase() == MoveCast.Phase.RELEASED && cast.style() == MoveStyle.WAVE) {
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

    static void play(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), sound, SoundSource.PLAYERS,
                volume, pitch);
    }
}
