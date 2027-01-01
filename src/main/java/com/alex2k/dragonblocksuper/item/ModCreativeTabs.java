package com.alex2k.dragonblocksuper.item;

import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

public class ModCreativeTabs {

    public static void addCreativeTabItems(
            BuildCreativeModeTabContentsEvent event
    ) {
        if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
            event.accept(ModItems.SAIBAMAN_SEED.get());
        }
        if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            event.accept(ModItems.DINOSAUR_MEAT.get());
            event.accept(ModItems.COOKED_DINOSAUR_MEAT.get());
        }
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            ModItems.CHARACTER_EGGS.forEach(egg -> event.accept(egg.get()));
        }
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(ModItems.POWER_POLE.get());
        }
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(ModItems.CAPSULE_STORAGE_SMALL.get());
            event.accept(ModItems.CAPSULE_STORAGE_MEDIUM.get());
            event.accept(ModItems.CAPSULE_STORAGE_LARGE.get());
            event.accept(ModItems.DRAGON_RADAR.get());
            ModItems.SCOUTERS.forEach(scouter -> event.accept(scouter.get()));
            event.accept(ModItems.WEIGHTED_TURTLE_SHELL.get());
        }
    }
}