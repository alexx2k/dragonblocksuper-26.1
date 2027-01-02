package com.alex2k.dragonblocksuper.story;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.network.StorySyncPayload;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.progression.Feats;
import com.alex2k.dragonblocksuper.story.encounter.Encounters;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Connects the story to the game: ticks, logins, reloads and shutdown. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class StoryEvents {
    private static final Set<Identifier> MISSING_SITES = new HashSet<>();

    private StoryEvents() {
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        if (server.getTickCount() % 20 == 0) {
            MISSING_SITES.clear();
            server.getPlayerList().getPlayers().forEach(player -> {
                Story.tick(player, MISSING_SITES);
                Places.look(player);
                DragonHunt.tick(player);
            });
            MISSING_SITES.addAll(StorySites.moving());
            StorySites.tickResidents(server);
        }
        boolean chosen = false;
        for (Identifier site : MISSING_SITES) {
            chosen |= StorySites.search(server, site);
        }
        if (chosen) {
            MISSING_SITES.removeAll(StorySites.positions(server).keySet());
            PacketDistributor.sendToAllPlayers(StorySyncPayload.of(server));
        }
        Encounters.tick(server);
        Demonstration.tick();
        DragonHunt.tick(server);
    }

    /** Sent on joining and after /reload. */
    @SubscribeEvent
    public static void syncData(OnDatapackSyncEvent event) {
        var payload = StorySyncPayload.of(event.getPlayerList().getServer());
        event.getRelevantPlayers().forEach(player -> PacketDistributor.sendToPlayer(player, payload));
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Story.refresh(player);
            player.syncData(ModAttachments.STORY);
            Feats.catchUp(player);
            Demonstration.remind(player);
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        Story.forgetDialogue(event.getEntity());
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.Clone event) {
        Story.forgetDialogue(event.getOriginal());
    }

    @SubscribeEvent
    public static void start(ServerStartedEvent event) {
        StorySites.separate(event.getServer());
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        MISSING_SITES.clear();
        Encounters.clear();
        Demonstration.clear();
        DragonHunt.clear();
        StorySites.clear();
        SmallTalk.clear();
    }

    /** A fight someone asked for is still theirs after they respawn, as a fight of the story would be. */
    @SubscribeEvent
    public static void keepChallenge(PlayerEvent.Clone event) {
        event.getOriginal().getExistingData(ModAttachments.CHALLENGE)
                .ifPresent(challenge -> event.getEntity().setData(ModAttachments.CHALLENGE, challenge));
    }
}
