package com.alex2k.dragonblocksuper;

import com.alex2k.dragonblocksuper.block.ModBlocks;
import com.alex2k.dragonblocksuper.entity.ModEntities;
import com.alex2k.dragonblocksuper.item.ModCreativeTabs;
import com.alex2k.dragonblocksuper.item.ModItems;
import com.alex2k.dragonblocksuper.menu.ModMenus;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;

@Mod(DragonBlockSuper.MODID)
public class DragonBlockSuper {
    public static final String MODID = "dragonblocksuper";
    public static final Logger LOGGER = LogUtils.getLogger();

    public DragonBlockSuper(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.SERVER, TrainingConfig.SPEC);

        ModAttachments.ATTACHMENT_TYPES.register(modEventBus);
        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
        ModEntities.ENTITY_TYPES.register(modEventBus);

        modEventBus.addListener(ModEntities::registerAttributes);
        modEventBus.addListener(ModCreativeTabs::addCreativeTabItems);
    }

}
