package com.example.exampleaddon;

import com.alex2k.dragonblocksuper.item.ModDataComponents;
import com.alex2k.dragonblocksuper.player.weight.TrainingWeight;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.Equippable;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** A training weight. The component does all the work, and the tooltip explains it. */
final class ExampleItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExampleAddon.MODID);

    static final DeferredItem<Item> HEAVY_BOOTS = ITEMS.registerSimpleItem("heavy_boots", properties -> properties
            .stacksTo(1)
            .component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.FEET).build())
            // 20% more Training Points from fights, 20% slower, 5% less damage.
            .component(ModDataComponents.TRAINING_WEIGHT.get(), new TrainingWeight(0.2F, 0.2F, 0.05F)));

    private ExampleItems() {
    }

    static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                event.accept(HEAVY_BOOTS.get());
            }
        });
    }
}
