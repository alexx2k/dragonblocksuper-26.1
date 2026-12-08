package com.alex2k.dragonblocksuper.client.input;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;

public class ModKeyMappings {

    public static final KeyMapping.Category DRAGON_BLOCK_BEYOND =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "dragon_block_beyond"));

    public static final KeyMapping CHARGE_KI = keyboard("restore_ki", KeyModifier.ALT, GLFW.GLFW_KEY_C);
    public static final KeyMapping RAISE_RELEASE = keyboard("raise_release", KeyModifier.NONE, GLFW.GLFW_KEY_C);
    public static final KeyMapping LOWER_RELEASE = keyboard("decrease_release", KeyModifier.CONTROL, GLFW.GLFW_KEY_C);
    public static final KeyMapping SUPER_SAIYAN = keyboard("super_saiyan", KeyModifier.NONE, GLFW.GLFW_KEY_G);
    public static final KeyMapping DESCEND = keyboard("descend", KeyModifier.NONE, GLFW.GLFW_KEY_H);
    public static final KeyMapping OPEN_FORM_MENU = keyboard("action_menu", KeyModifier.NONE, GLFW.GLFW_KEY_X);
    public static final KeyMapping USE_TECHNIQUE_1 = new KeyMapping("key.dragonblocksuper.fire_technique",
            KeyConflictContext.IN_GAME, KeyModifier.CONTROL, InputConstants.Type.MOUSE,
            GLFW.GLFW_MOUSE_BUTTON_RIGHT, DRAGON_BLOCK_BEYOND);
    public static final KeyMapping OPEN_CHARACTER_SCREEN =
            keyboard("open_character_screen", KeyModifier.NONE, GLFW.GLFW_KEY_V);

    private static KeyMapping keyboard(String action, KeyModifier modifier, int key) {
        return new KeyMapping("key.dragonblocksuper." + action, KeyConflictContext.IN_GAME, modifier,
                InputConstants.Type.KEYSYM, key, DRAGON_BLOCK_BEYOND);
    }

    @EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
    public static class ClientKeyHandler {
        @SubscribeEvent
        public static void registerKeys(RegisterKeyMappingsEvent event) {
            event.registerCategory(DRAGON_BLOCK_BEYOND);
            event.register(CHARGE_KI);
            event.register(RAISE_RELEASE);
            event.register(LOWER_RELEASE);
            event.register(SUPER_SAIYAN);
            event.register(DESCEND);
            event.register(OPEN_FORM_MENU);
            event.register(USE_TECHNIQUE_1);
            event.register(OPEN_CHARACTER_SCREEN);
        }
    }
}
