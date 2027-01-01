package com.alex2k.dragonblocksuper.story;

import com.alex2k.dragonblocksuper.player.data.Journey;
import com.alex2k.dragonblocksuper.player.progression.Feats;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/** Roshi's old map to the nearest dinosaur island, given once after Chapter 1. */
final class IslandMap {
    private static final TagKey<Structure> ISLANDS = TagKey.create(Registries.STRUCTURE, StorySites.id("on_island_maps"));
    private static final String FEAT = "island_map";
    /** Counted in the spacing of the structure, so this covers some 13 000 blocks each way. */
    private static final int SEARCH = 20;
    private static final byte SCALE = 2;

    private IslandMap() {
    }

    /** False if there is nothing to give: already had, already been there, no room or no island in reach. */
    static boolean give(ServerPlayer player) {
        var level = player.level();
        if (Feats.has(player, FEAT) || Journey.of(player).places().containsKey(Places.DINOSAUR_ISLAND)
                || level.dimension() != Level.OVERWORLD || player.getInventory().getFreeSlot() < 0) {
            return false;
        }
        var island = level.findNearestMapStructure(ISLANDS, player.blockPosition(), SEARCH, false);
        if (island == null) {
            return false;
        }
        var map = MapItem.create(level, island.getX(), island.getZ(), SCALE, true, true);
        MapItem.renderBiomePreviewMap(level, map);
        MapItemSavedData.addTargetDecoration(map, island, "+", MapDecorationTypes.RED_X);
        map.set(DataComponents.ITEM_NAME, Component.translatable("item.dragonblocksuper.island_map"));
        if (!player.getInventory().add(map)) {
            return false;
        }
        Feats.grant(player, FEAT);
        return true;
    }
}
