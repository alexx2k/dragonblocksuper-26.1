package com.alex2k.dragonblocksuper.item;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.block.ModBlocks;
import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.item.storage.CapsuleSize;
import com.alex2k.dragonblocksuper.item.storage.CapsuleStorageItem;
import com.alex2k.dragonblocksuper.player.weight.TrainingWeight;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.Equippable;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {

    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(DragonBlockSuper.MODID);

    public static final DeferredItem<BlockItem> SAIBAMAN_SEED =
            ITEMS.registerItem(
                    "saibaman_seed",
                    properties -> new BlockItem(ModBlocks.SAIBAMAN_PLANT.get(), properties),
                    properties -> properties.useItemDescriptionPrefix()
            );

    public static final DeferredItem<CapsuleStorageItem> CAPSULE_STORAGE_SMALL =
            capsule("capsule_storage_small", CapsuleSize.SMALL);
    public static final DeferredItem<CapsuleStorageItem> CAPSULE_STORAGE_MEDIUM =
            capsule("capsule_storage_medium", CapsuleSize.MEDIUM);
    public static final DeferredItem<CapsuleStorageItem> CAPSULE_STORAGE_LARGE =
            capsule("capsule_storage_large", CapsuleSize.LARGE);

    /** From the big creatures of the stony island. A roast fills a whole person. */
    public static final DeferredItem<Item> DINOSAUR_MEAT = ITEMS.registerSimpleItem("dinosaur_meat",
            properties -> properties.food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.3F).build()));
    public static final DeferredItem<Item> COOKED_DINOSAUR_MEAT = ITEMS.registerSimpleItem("cooked_dinosaur_meat",
            properties -> properties.food(new FoodProperties.Builder().nutrition(14).saturationModifier(0.8F).build()));

    /** Shows the way to the current quest. The needle and the tracker both read the client's story. */
    public static final DeferredItem<RadarItem> DRAGON_RADAR =
            ITEMS.registerItem("dragon_radar", RadarItem::new, properties -> properties.stacksTo(1));

    public static final DeferredItem<NimbusItem> FLYING_NIMBUS =
            ITEMS.registerItem("flying_nimbus", NimbusItem::new, properties -> properties.stacksTo(1));

    /** One for every lens colour. */
    public static final List<DeferredItem<ScouterItem>> SCOUTERS = Arrays.stream(ScouterItem.Lens.values())
            .map(lens -> ITEMS.registerItem(lens.id() + "_scouter", properties -> new ScouterItem(properties, lens),
                    ScouterItem::equipment))
            .toList();

    /** Roshi's. Worn on the back, or over the chest without Curios. No equipment asset: it has a model of its own. */
    public static final DeferredItem<Item> WEIGHTED_TURTLE_SHELL = ITEMS.registerSimpleItem("weighted_turtle_shell",
            properties -> properties.stacksTo(1)
                    .component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.CHEST)
                            .setEquipSound(SoundEvents.ARMOR_EQUIP_TURTLE).setDamageOnHurt(false)
                            .setAllowedEntities(EntityType.PLAYER).build())
                    .component(ModDataComponents.TRAINING_WEIGHT.get(), new TrainingWeight(0.3F, 0.15F, 0.15F)));

    /** Goku's. It is drawn by a layer of its own in the hands of players, because it grows. */
    public static final DeferredItem<PowerPoleItem> POWER_POLE =
            ITEMS.registerItem("power_pole", PowerPoleItem::new, PowerPoleItem::staff);

    /** One for every character, in story order. */
    public static final List<DeferredItem<SpawnEggItem>> CHARACTER_EGGS = CharacterKind.all()
            .filter(kind -> kind != CharacterKind.GUM && kind != CharacterKind.MARKED_STONE)
            .map(kind -> ITEMS.registerItem(kind.id() + "_spawn_egg", SpawnEggItem::new,
                    properties -> properties.spawnEgg(BuiltInRegistries.ENTITY_TYPE.getValue(
                            Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, kind.id())))))
            .toList();

    private static DeferredItem<CapsuleStorageItem> capsule(String name, CapsuleSize size) {
        return ITEMS.registerItem(
                name,
                properties -> new CapsuleStorageItem(properties, size),
                properties -> properties
                        .stacksTo(1)
                        .component(
                                DataComponents.TOOLTIP_DISPLAY,
                                TooltipDisplay.DEFAULT.withHidden(
                                        DataComponents.CONTAINER,
                                        true
                                )
                        )
        );
    }

}
