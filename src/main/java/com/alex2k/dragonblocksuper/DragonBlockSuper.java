package com.alex2k.dragonblocksuper;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(DragonBlockSuper.MODID)
public class DragonBlockSuper {
    public static final String MODID = "dragonblocksuper";
    public static final Logger LOGGER = LogUtils.getLogger();

    public DragonBlockSuper(IEventBus modEventBus, ModContainer modContainer) {
    }
}
