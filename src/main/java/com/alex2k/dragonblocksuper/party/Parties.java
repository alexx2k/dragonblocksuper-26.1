package com.alex2k.dragonblocksuper.party;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ServerConfig;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Small groups of friends. Members cannot hurt each other, share the Dragon Balls they find and finish quest steps
 * together. Saved with the world, so a party is still there after a restart.
 */
public final class Parties {
    /** How long an invitation stands. */
    private static final int INVITATION_TICKS = 20 * 60;

    /** @param name as it was when they were last here, for those who are away */
    public record Member(UUID id, String name) {
        static final Codec<Member> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("id").forGetter(Member::id),
                Codec.STRING.fieldOf("name").forGetter(Member::name)).apply(instance, Member::new));

        static Member of(ServerPlayer player) {
            return new Member(player.getUUID(), player.getGameProfile().name());
        }
    }

    private static final class Saved extends SavedData {
        static final Codec<Saved> CODEC = Member.CODEC.listOf().listOf().fieldOf("parties").codec()
                .xmap(Saved::new, saved -> saved.parties.stream().map(List::copyOf).toList());
        static final SavedDataType<Saved> TYPE = new SavedDataType<>(
                Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "parties"), () -> new Saved(List.of()), CODEC);
        /** The first member of each leads it. */
        final List<List<Member>> parties = new ArrayList<>();

        Saved(List<List<Member>> parties) {
            parties.forEach(party -> this.parties.add(new ArrayList<>(party)));
        }
    }

    private record Invitation(UUID from, int until) {
    }

    private static final Map<UUID, Invitation> INVITATIONS = new HashMap<>();

    private Parties() {
    }

    private static Saved saved(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Saved.TYPE);
    }

    private static Optional<List<Member>> find(MinecraftServer server, UUID player) {
        return saved(server).parties.stream()
                .filter(party -> party.stream().anyMatch(member -> member.id().equals(player))).findFirst();
    }

    /** Everyone in a player's party, the leader first and themselves included. Empty without one. */
    public static List<Member> members(ServerPlayer player) {
        return find(player.level().getServer(), player.getUUID()).map(List::copyOf).orElse(List.of());
    }

    /** The others of the party who are in the game right now. */
    public static List<ServerPlayer> mates(ServerPlayer player) {
        var players = player.level().getServer().getPlayerList();
        return members(player).stream().filter(member -> !member.id().equals(player.getUUID()))
                .map(member -> players.getPlayer(member.id())).filter(mate -> mate != null).toList();
    }

    public static boolean together(Entity one, Entity other) {
        return one instanceof ServerPlayer player && other instanceof ServerPlayer mate && player != mate
                && members(player).stream().anyMatch(member -> member.id().equals(mate.getUUID()));
    }

    /** Members are safe from each other, unless they agreed to a duel. */
    public static boolean protects(Entity attacker, Entity target) {
        return together(attacker, target) && !Duels.between(attacker, target);
    }

    static Optional<ServerPlayer> invitedBy(ServerPlayer player) {
        var server = player.level().getServer();
        var invitation = INVITATIONS.get(player.getUUID());
        return invitation == null || invitation.until() < server.getTickCount() ? Optional.empty()
                : Optional.ofNullable(server.getPlayerList().getPlayer(invitation.from()));
    }

    public static void invite(ServerPlayer player, ServerPlayer other) {
        var server = player.level().getServer();
        var party = members(player);
        if (player == other) {
            return;
        } else if (ServerConfig.PARTY_SIZE.get() < 2) {
            tell(player, "off");
        } else if (!party.isEmpty() && !party.getFirst().id().equals(player.getUUID())) {
            tell(player, "only_leader");
        } else if (party.size() >= ServerConfig.PARTY_SIZE.get()) {
            tell(player, "full");
        } else if (!members(other).isEmpty()) {
            tell(player, "taken", other.getDisplayName());
        } else if (invitedBy(other).isPresent()) {
            // Also keeps one player from flooding another with messages.
            tell(player, "waiting", other.getDisplayName());
        } else {
            INVITATIONS.put(other.getUUID(), new Invitation(player.getUUID(), server.getTickCount() + INVITATION_TICKS));
            tell(player, "invited", other.getDisplayName());
            Requests.ask(other, Component.translatable("party.dragonblocksuper.invitation", player.getDisplayName()), "party");
        }
    }

    public static void answer(ServerPlayer player, boolean yes) {
        var from = invitedBy(player).orElse(null);
        INVITATIONS.remove(player.getUUID());
        if (from == null) {
            tell(player, "no_invitation");
            return;
        }
        if (!yes) {
            tell(from, "declined", player.getDisplayName());
            return;
        }
        var saved = saved(player.level().getServer());
        var party = find(player.level().getServer(), from.getUUID()).orElse(null);
        if (!members(player).isEmpty() || party != null && party.size() >= ServerConfig.PARTY_SIZE.get()) {
            tell(player, "full");
            return;
        }
        if (party == null) {
            party = new ArrayList<>(List.of(Member.of(from)));
            saved.parties.add(party);
        }
        party.add(Member.of(player));
        saved.setDirty();
        tell(player, "joined");
        mates(player).forEach(mate -> tell(mate, "has_joined", player.getDisplayName()));
    }

    public static void leave(ServerPlayer player) {
        var mates = mates(player);
        if (remove(player.level().getServer(), player.getUUID())) {
            tell(player, "left");
            mates.forEach(mate -> tell(mate, "has_left", player.getDisplayName()));
        }
    }

    /** The leader sends someone away, who may not be in the game. */
    public static void dismiss(ServerPlayer leader, UUID other) {
        var party = members(leader);
        if (party.isEmpty() || !party.getFirst().id().equals(leader.getUUID()) || other.equals(leader.getUUID())) {
            return;
        }
        party.stream().filter(member -> member.id().equals(other)).findFirst().ifPresent(member -> {
            var server = leader.level().getServer();
            remove(server, other);
            tell(leader, "has_left", Component.literal(member.name()));
            mates(leader).forEach(mate -> tell(mate, "has_left", Component.literal(member.name())));
            var gone = server.getPlayerList().getPlayer(other);
            if (gone != null) {
                tell(gone, "dismissed");
            }
        });
    }

    private static boolean remove(MinecraftServer server, UUID player) {
        var party = find(server, player).orElse(null);
        if (party == null) {
            return false;
        }
        var saved = saved(server);
        party.removeIf(member -> member.id().equals(player));
        if (party.size() < 2) {
            saved.parties.remove(party);
        }
        saved.setDirty();
        return true;
    }

    /** Names can change while someone is away. */
    static void arrived(ServerPlayer player) {
        var server = player.level().getServer();
        find(server, player.getUUID()).ifPresent(party -> {
            var now = Member.of(player);
            party.replaceAll(member -> member.id().equals(now.id()) ? now : member);
            saved(server).setDirty();
        });
    }

    static void clear() {
        INVITATIONS.clear();
    }

    /** A line in the chat that explains what happened to the party. */
    private static void tell(ServerPlayer player, String key, Object... about) {
        player.sendSystemMessage(Component.translatable("party.dragonblocksuper." + key, about));
    }
}
