package com.alex2k.dragonblocksuper.client;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.hud.KiHudLayer;
import com.alex2k.dragonblocksuper.client.screen.CapsuleStorageScreen;
import com.alex2k.dragonblocksuper.menu.ModMenus;
import com.alex2k.dragonblocksuper.network.PlayerDataSyncPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

@EventBusSubscriber(
        modid = DragonBlockSuper.MODID,
        value = Dist.CLIENT
)
public class ClientModEvents {

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(
                ModMenus.CAPSULE_STORAGE.get(),
                CapsuleStorageScreen::new
        );
    }

    @SubscribeEvent
    public static void registerClientPayloadHandlers(
            RegisterClientPayloadHandlersEvent event
    ) {
        event.register(
                PlayerDataSyncPayload.TYPE,
                ClientPayloadHandler::handlePlayerDataSync
        );
    }

    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(
                Identifier.fromNamespaceAndPath(
                        DragonBlockSuper.MODID,
                        "ki_bar"
                ),
                KiHudLayer::render
        );
    }
}