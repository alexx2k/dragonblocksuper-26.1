package com.alex2k.dragonblocksuper.party;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.network.PartyPayload;
import com.alex2k.dragonblocksuper.player.data.Journey;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Keeps every member's screen up to date, and cleans up. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class PartyEvents {
    private static final int UPDATE_TICKS = 10;
    private static final Map<UUID, PartyPayload> SENT = new HashMap<>();

    private PartyEvents() {
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        Duels.tick(server);
        if (server.getTickCount() % UPDATE_TICKS == 0) {
            for (var player : server.getPlayerList().getPlayers()) {
                var now = view(player);
                if (!now.equals(SENT.getOrDefault(player.getUUID(), PartyPayload.NONE))) {
                    SENT.put(player.getUUID(), now);
                    PacketDistributor.sendToPlayer(player, now);
                }
            }
        }
    }

    private static PartyPayload view(ServerPlayer player) {
        var players = player.level().getServer().getPlayerList();
        var members = Parties.members(player).stream().limit(16).map(member -> {
            var mate = players.getPlayer(member.id());
            return mate == null ? new PartyPayload.Member(member.id(), member.name(), -1, 0, 0)
                    : new PartyPayload.Member(member.id(), member.name(),
                            Math.round(100 * mate.getHealth() / mate.getMaxHealth()),
                            PlayerDataHelper.get(mate).getLevel(), Journey.of(mate).balls());
        }).toList();
        return new PartyPayload(members,
                Parties.invitedBy(player).map(from -> from.getGameProfile().name()),
                Duels.challengedBy(player).map(from -> from.getGameProfile().name()), Duels.opponent(player));
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Parties.arrived(player);
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        SENT.remove(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer player) {
            Duels.giveUp(player);
            Duels.tick(player.level().getServer());
        }
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        SENT.clear();
        Parties.clear();
        Duels.clear();
    }
}
