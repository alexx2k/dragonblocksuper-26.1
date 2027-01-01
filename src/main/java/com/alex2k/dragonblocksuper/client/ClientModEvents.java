package com.alex2k.dragonblocksuper.client;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.mind.Meditation;
import com.alex2k.dragonblocksuper.client.aura.AuraRenderer;
import com.alex2k.dragonblocksuper.client.combat.LockOn;
import com.alex2k.dragonblocksuper.client.combat.ScouterHud;
import com.alex2k.dragonblocksuper.client.flight.FlightHud;
import com.alex2k.dragonblocksuper.client.form.AwakeningScene;
import com.alex2k.dragonblocksuper.client.hud.HealthHud;
import com.alex2k.dragonblocksuper.client.hud.Hints;
import com.alex2k.dragonblocksuper.client.hud.KiHudLayer;
import com.alex2k.dragonblocksuper.client.hud.SkillHud;
import com.alex2k.dragonblocksuper.client.screen.CapsuleStorageScreen;
import com.alex2k.dragonblocksuper.client.story.SceneSkip;
import com.alex2k.dragonblocksuper.client.story.StoryTracker;
import com.alex2k.dragonblocksuper.menu.ModMenus;
import com.alex2k.dragonblocksuper.network.FlashPayload;
import com.alex2k.dragonblocksuper.network.PlayerDataSyncPayload;
import com.alex2k.dragonblocksuper.client.sense.SenseHud;
import com.alex2k.dragonblocksuper.network.PowerReadingPayload;
import com.alex2k.dragonblocksuper.network.SensedPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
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
        event.register(FlashPayload.TYPE, (payload, context) -> ScreenEffects.flash(payload));
        event.register(SensedPayload.TYPE, (payload, context) -> SenseHud.receive(payload));
        event.register(PowerReadingPayload.TYPE, (payload, context) -> ScouterHud.read(payload));
        event.register(
                PlayerDataSyncPayload.TYPE,
                ClientPayloadHandler::handlePlayerDataSync
        );
    }

    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        // Under every other layer, so it never hides the HUD.
        event.registerBelowAll(
                Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "first_person_aura"),
                AuraRenderer::renderFirstPerson
        );

        // Under the crosshair and the rest of the HUD.
        event.registerBelowAll(
                Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "closed_eyes"),
                Meditation::render
        );
        event.registerBelow(
                VanillaGuiLayers.CROSSHAIR,
                Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "ki_sense"),
                SenseHud::render
        );
        event.registerBelow(
                VanillaGuiLayers.CROSSHAIR,
                Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "scouter"),
                ScouterHud::render
        );
        event.registerBelow(
                VanillaGuiLayers.CROSSHAIR,
                Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "lock_on"),
                LockOn::render
        );

        event.registerBelow(
                VanillaGuiLayers.CROSSHAIR,
                Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "flash"),
                ScreenEffects::render
        );
        event.registerAbove(
                VanillaGuiLayers.OVERLAY_MESSAGE,
                Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "hints"),
                Hints::render
        );

        event.registerAbove(
                VanillaGuiLayers.OVERLAY_MESSAGE,
                Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "skip_scene"),
                SceneSkip::render
        );

        event.registerBelow(
                Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "skip_scene"),
                Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "awakening"),
                AwakeningScene::render
        );

        event.replaceLayer(VanillaGuiLayers.PLAYER_HEALTH, HealthHud::render);

        event.registerAbove(
                VanillaGuiLayers.HOTBAR,
                Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "flight_icon"),
                FlightHud::render
        );

        event.registerAbove(
                VanillaGuiLayers.HOTBAR,
                Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "skill_icons"),
                SkillHud::render
        );

        // Under the boss bars and everything after them, so it never covers those.
        event.registerBelow(
                VanillaGuiLayers.BOSS_OVERLAY,
                Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "story_tracker"),
                StoryTracker::render
        );

        // Just above the air bubbles, so the narrow layout can stack on vanilla's status rows.
        event.registerAbove(
                VanillaGuiLayers.AIR_LEVEL,
                Identifier.fromNamespaceAndPath(
                        DragonBlockSuper.MODID,
                        "ki_bar"
                ),
                KiHudLayer::render
        );
    }
}