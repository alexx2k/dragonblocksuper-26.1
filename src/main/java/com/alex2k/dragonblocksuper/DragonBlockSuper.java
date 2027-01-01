package com.alex2k.dragonblocksuper;

import com.alex2k.dragonblocksuper.block.ModBlocks;
import com.alex2k.dragonblocksuper.compat.Accessories;
import com.alex2k.dragonblocksuper.entity.ModEntities;
import com.alex2k.dragonblocksuper.item.ModCreativeTabs;
import com.alex2k.dragonblocksuper.item.ModDataComponents;
import com.alex2k.dragonblocksuper.item.ModItems;
import com.alex2k.dragonblocksuper.menu.ModMenus;
import com.alex2k.dragonblocksuper.move.Moves;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.entity.wild.WildSpawns;
import com.alex2k.dragonblocksuper.worldgen.ModStructures;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import org.slf4j.Logger;

@Mod(DragonBlockSuper.MODID)
public class DragonBlockSuper {
    public static final String MODID = "dragonblocksuper";
    public static final Logger LOGGER = LogUtils.getLogger();

    public DragonBlockSuper(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
        modContainer.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);

        // Loads the class, so the mod's own moves come before those of any addon.
        Moves.all();

        ModAttachments.ATTACHMENT_TYPES.register(modEventBus);
        ModSounds.SOUNDS.register(modEventBus);
        ModBlocks.BLOCKS.register(modEventBus);
        ModStructures.TYPES.register(modEventBus);
        ModStructures.PIECES.register(modEventBus);
        ModDataComponents.COMPONENTS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
        ModEntities.ENTITY_TYPES.register(modEventBus);

        modEventBus.addListener(ModEntities::registerAttributes);
        modEventBus.addListener(WildSpawns::register);
        modEventBus.addListener(ModCreativeTabs::addCreativeTabItems);
        modEventBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(Accessories::register));
    }

}
