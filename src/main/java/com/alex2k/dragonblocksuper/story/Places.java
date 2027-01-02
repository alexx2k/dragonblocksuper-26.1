package com.alex2k.dragonblocksuper.story;

import com.alex2k.dragonblocksuper.player.data.Journey;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/** Notices which places of the mod each player has been to, for the map in the journal. */
public final class Places {
    private static final double RANGE = 40;
    public static final Identifier KORIN_VILLAGE = StorySites.id("korin_village");
    public static final Identifier DINOSAUR_ISLAND = StorySites.id("dinosaur_island");

    private Places() {
    }

    /** About once a second. */
    static void look(ServerPlayer player) {
        var level = player.level();
        if (level.dimension() != Level.OVERWORLD || player.isSpectator()
                || !player.getData(ModAttachments.CHARACTER_APPEARANCE).created()) {
            return;
        }
        var known = Journey.of(player).places();
        StorySites.positions(level.getServer()).forEach((site, at) -> {
            if (!StorySites.isPart(site) && !site.equals(StorySites.LAUNCH_ROAD)
                    && !site.equals(StorySites.ARRIVAL) && !site.equals(StorySites.RUINS) && !known.containsKey(site)
                    && player.distanceToSqr(at.getCenter()) < RANGE * RANGE) {
                found(player, site, at);
            }
        });
        for (var place : new Identifier[] {KORIN_VILLAGE, DINOSAUR_ISLAND}) {
            if (known.containsKey(place) || player.tickCount % 60 >= 20) {
                continue;
            }
            level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(ResourceKey.create(Registries.STRUCTURE, place))
                    .map(structure -> level.structureManager().getStructureWithPieceAt(player.blockPosition(), structure.value()))
                    .filter(start -> start.isValid())
                    .ifPresent(start -> found(player, place, start.getBoundingBox().getCenter()));
        }
    }

    private static void found(ServerPlayer player, Identifier place, BlockPos at) {
        player.setData(ModAttachments.JOURNEY, Journey.of(player).withPlace(place, at));
        player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.place_found",
                Component.translatable(nameKey(place))));
        if (place.equals(DINOSAUR_ISLAND)) {
            com.alex2k.dragonblocksuper.player.progression.Feats.grant(player, "dinosaur_island");
        }
    }

    public static String nameKey(Identifier place) {
        return "place." + place.getNamespace() + "." + place.getPath();
    }
}
