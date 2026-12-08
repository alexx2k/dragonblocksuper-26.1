package com.alex2k.dragonblocksuper.client.input;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

public class ModKeyMappings {

    public static final KeyMapping.Category DRAGON_BLOCK_BEYOND =
            new KeyMapping.Category(
                    Identifier.fromNamespaceAndPath(
                            DragonBlockSuper.MODID,
                            "dragon_block_beyond"
                    )
            );

    public static final KeyMapping CHARGE_KI = new KeyMapping(
            "key.dragonblocksuper.charge_ki",
            GLFW.GLFW_KEY_C,
            DRAGON_BLOCK_BEYOND
    );

    public static final KeyMapping SUPER_SAIYAN = new KeyMapping(
            "key.dragonblocksuper.super_saiyan",
            GLFW.GLFW_KEY_G,
            DRAGON_BLOCK_BEYOND
    );

    public static final KeyMapping OPEN_FORM_MENU = new KeyMapping(
            "key.dragonblocksuper.forms.open", GLFW.GLFW_KEY_K, DRAGON_BLOCK_BEYOND
    );

    public static final KeyMapping USE_TECHNIQUE_1 = new KeyMapping(
            "key.dragonblocksuper.use_technique_1",
            GLFW.GLFW_KEY_R,
            DRAGON_BLOCK_BEYOND
    );

    public static final KeyMapping OPEN_CHARACTER_SCREEN = new KeyMapping(
            "key.dragonblocksuper.open_character_screen",
            GLFW.GLFW_KEY_V,
            DRAGON_BLOCK_BEYOND
    );

    @EventBusSubscriber(
            modid = DragonBlockSuper.MODID,
            value = Dist.CLIENT
    )
    public static class ClientKeyHandler {

        @SubscribeEvent
        public static void registerKeys(RegisterKeyMappingsEvent event) {
            event.registerCategory(DRAGON_BLOCK_BEYOND);
            event.register(CHARGE_KI);
            event.register(SUPER_SAIYAN);
            event.register(OPEN_FORM_MENU);
            event.register(USE_TECHNIQUE_1);
            event.register(OPEN_CHARACTER_SCREEN);
        }
    }
}
