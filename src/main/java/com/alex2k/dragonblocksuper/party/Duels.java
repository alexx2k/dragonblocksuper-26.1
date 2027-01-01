package com.alex2k.dragonblocksuper.party;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.ServerConfig;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Friendly duels. Nobody dies and nothing is lost: the blow that would end it leaves the loser standing, and both get
 * back the health they had.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class Duels {
    private static final int CHALLENGE_TICKS = 20 * 60;
    private static final double CHALLENGE_RANGE = 48;
    /** Going further apart than this gives up. */
    private static final double LEAVE_RANGE = 96;
    private static final int COUNTDOWN = 60;
    private static final int LONGEST = 20 * 60 * 5;
    /** A moment in which nothing that was still flying can hurt anyone. */
    private static final int PEACE_TICKS = 40;

    private record Challenge(UUID from, int until) {
    }

    private static final class Duel {
        private final ServerPlayer one;
        private final ServerPlayer other;
        private final float oneHealth;
        private final float otherHealth;
        private int ticks;
        private ServerPlayer loser;

        private Duel(ServerPlayer one, ServerPlayer other) {
            this.one = one;
            this.other = other;
            oneHealth = one.getHealth();
            otherHealth = other.getHealth();
        }

        private boolean has(Entity player) {
            return player == one || player == other;
        }
    }

    private static final Map<UUID, Challenge> CHALLENGES = new HashMap<>();
    private static final List<Duel> DUELS = new ArrayList<>();
    /** Players who just finished one, and until when nobody of it can hurt them. */
    private static final Map<UUID, Integer> PEACE = new HashMap<>();

    private Duels() {
    }

    private static Optional<Duel> of(Entity player) {
        return DUELS.stream().filter(duel -> duel.has(player)).findFirst();
    }

    public static boolean isDueling(Entity player) {
        return of(player).isPresent();
    }

    public static boolean between(Entity one, Entity other) {
        return one != other && of(one).filter(duel -> duel.has(other)).isPresent();
    }

    static Optional<UUID> opponent(ServerPlayer player) {
        return of(player).map(duel -> (duel.one == player ? duel.other : duel.one).getUUID());
    }

    static Optional<ServerPlayer> challengedBy(ServerPlayer player) {
        var server = player.level().getServer();
        var challenge = CHALLENGES.get(player.getUUID());
        return challenge == null || challenge.until() < server.getTickCount() ? Optional.empty()
                : Optional.ofNullable(server.getPlayerList().getPlayer(challenge.from()));
    }

    private static boolean ready(ServerPlayer player, ServerPlayer other) {
        return player.isAlive() && other.isAlive() && !player.isSpectator() && !other.isSpectator()
                && !player.isCreative() && !other.isCreative() && player.level() == other.level()
                && player.distanceTo(other) < CHALLENGE_RANGE;
    }

    public static void challenge(ServerPlayer player, ServerPlayer other) {
        if (player == other) {
            return;
        } else if (!ServerConfig.DUELS.get() || !player.level().isPvpAllowed()) {
            tell(player, "off");
        } else if (isDueling(player) || isDueling(other)) {
            tell(player, "busy");
        } else if (!ready(player, other)) {
            tell(player, "too_far", other.getDisplayName());
        } else if (challengedBy(other).isPresent()) {
            tell(player, "waiting", other.getDisplayName());
        } else {
            CHALLENGES.put(other.getUUID(),
                    new Challenge(player.getUUID(), player.level().getServer().getTickCount() + CHALLENGE_TICKS));
            tell(player, "asked", other.getDisplayName());
            Requests.ask(other, Component.translatable("duel.dragonblocksuper.challenge", player.getDisplayName()), "duel");
        }
    }

    public static void answer(ServerPlayer player, boolean yes) {
        var from = challengedBy(player).orElse(null);
        CHALLENGES.remove(player.getUUID());
        if (from == null) {
            tell(player, "no_challenge");
        } else if (!yes) {
            tell(from, "declined", player.getDisplayName());
        } else if (!ServerConfig.DUELS.get() || !player.level().isPvpAllowed()) {
            tell(player, "off");
        } else if (isDueling(player) || isDueling(from)) {
            tell(player, "busy");
        } else if (!ready(player, from)) {
            tell(player, "too_far", from.getDisplayName());
        } else {
            DUELS.add(new Duel(from, player));
        }
    }

    /** Ends a duel early. Whoever asks has lost. */
    public static void giveUp(ServerPlayer player) {
        of(player).ifPresent(duel -> duel.loser = player);
    }

    /** Every tick. */
    static void tick(MinecraftServer server) {
        PEACE.values().removeIf(until -> until < server.getTickCount());
        for (var duel : List.copyOf(DUELS)) {
            if (duel.ticks < COUNTDOWN && duel.ticks % 20 == 0) {
                title(duel, Component.literal(Integer.toString((COUNTDOWN - duel.ticks) / 20)));
                sound(duel, 1);
            } else if (duel.ticks == COUNTDOWN) {
                title(duel, Component.translatable("duel.dragonblocksuper.start"));
                sound(duel, 2);
            }
            duel.ticks++;
            boolean oneGone = gone(duel.one);
            if (duel.loser == null && (oneGone || gone(duel.other))) {
                duel.loser = oneGone ? duel.one : duel.other;
            }
            boolean apart = duel.one.level() != duel.other.level() || duel.one.distanceTo(duel.other) > LEAVE_RANGE;
            if (duel.loser != null || apart || duel.ticks > LONGEST) {
                finish(server, duel);
            }
        }
    }

    private static boolean gone(ServerPlayer player) {
        return player.isRemoved() || !player.isAlive() || player.hasDisconnected() || player.isSpectator();
    }

    private static void finish(MinecraftServer server, Duel duel) {
        DUELS.remove(duel);
        restore(server, duel.one, duel.oneHealth);
        restore(server, duel.other, duel.otherHealth);
        var winner = duel.loser == duel.one ? duel.other : duel.one;
        var news = duel.loser == null
                ? Component.translatable("duel.dragonblocksuper.draw", duel.one.getDisplayName(), duel.other.getDisplayName())
                : Component.translatable("duel.dragonblocksuper.won", winner.getDisplayName(), duel.loser.getDisplayName());
        for (var player : server.getPlayerList().getPlayers()) {
            if (duel.has(player) || player.level() == winner.level() && player.distanceTo(winner) < LEAVE_RANGE
                    || Parties.together(player, winner)) {
                player.sendSystemMessage(news);
            }
        }
        if (duel.loser != null) {
            winner.level().playSound(null, winner.blockPosition(), ModSounds.STORY_QUEST_DONE.get(), SoundSource.PLAYERS, 0.7F, 1);
        }
    }

    /** At least as well as before. Anything eaten in between still counts. */
    private static void restore(MinecraftServer server, ServerPlayer player, float health) {
        if (player.isAlive()) {
            player.setHealth(Math.max(player.getHealth(), health));
            player.clearFire();
            player.resetFallDistance();
            PEACE.put(player.getUUID(), server.getTickCount() + PEACE_TICKS);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void protect(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || ignores(event.getSource())) {
            return;
        }
        var attacker = event.getSource().getEntity();
        boolean byPlayer = attacker instanceof ServerPlayer && attacker != player;
        if (byPlayer && (Parties.protects(attacker, player) || PEACE.containsKey(player.getUUID()))
                || byPlayer && of(player).filter(duel -> !duel.has(attacker) || duel.ticks <= COUNTDOWN).isPresent()) {
            event.setCanceled(true);
        }
    }

    /** What would kill a fighter ends the duel instead, a fall after a heavy blow included. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void lastBlow(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || ignores(event.getSource())) {
            return;
        }
        of(player).filter(duel -> event.getNewDamage() >= player.getHealth() + player.getAbsorptionAmount())
                .ifPresent(duel -> {
                    event.setNewDamage(Math.max(0, player.getHealth() + player.getAbsorptionAmount() - 1));
                    if (duel.loser == null) {
                        duel.loser = player;
                    }
                });
    }

    /** The void and /kill always work. */
    private static boolean ignores(DamageSource source) {
        return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    private static void title(Duel duel, Component text) {
        for (var player : List.of(duel.one, duel.other)) {
            player.connection.send(new ClientboundSetTitlesAnimationPacket(2, 14, 4));
            player.connection.send(new ClientboundSetTitleTextPacket(text));
        }
    }

    private static void sound(Duel duel, float pitch) {
        for (var player : List.of(duel.one, duel.other)) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.6F, pitch);
        }
    }

    private static void tell(ServerPlayer player, String key, Object... about) {
        player.sendSystemMessage(Component.translatable("duel.dragonblocksuper." + key, about));
    }

    static void clear() {
        CHALLENGES.clear();
        DUELS.clear();
        PEACE.clear();
    }
}
