package com.alex2k.dragonblocksuper.client.input;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.FormRadialScreen;
import com.alex2k.dragonblocksuper.client.screen.CharacterScreen;
import com.alex2k.dragonblocksuper.network.ChargingPayload;
import com.alex2k.dragonblocksuper.network.SuperSaiyanPayload;
import com.alex2k.dragonblocksuper.network.UseTechniquePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

@EventBusSubscriber(
        modid = DragonBlockSuper.MODID,
        value = Dist.CLIENT
)
public class ClientInputHandler {


    private static boolean wasCharging;
    private static LocalPlayer transformationPlayer;
    private static boolean wasTransformHeld;


    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            transformationPlayer = null;
            wasCharging = false;
            return;
        }
        handleTransformationInput(minecraft);
        while (ModKeyMappings.OPEN_FORM_MENU.consumeClick()) {
            if (minecraft.screen == null && minecraft.player.isAlive() && !minecraft.player.isSpectator()) {
                minecraft.setScreen(new FormRadialScreen());
            }
        }

        boolean isCharging = ModKeyMappings.CHARGE_KI.isDown();
        if (isCharging != wasCharging) {
            ClientPacketDistributor.sendToServer(new ChargingPayload(isCharging));
            wasCharging = isCharging;
        }

        while (ModKeyMappings.USE_TECHNIQUE_1.consumeClick()) {
            ClientPacketDistributor.sendToServer(new UseTechniquePayload(0));
        }

        while (ModKeyMappings.OPEN_CHARACTER_SCREEN.consumeClick()) {
            minecraft.setScreen(new CharacterScreen());
        }
    }

    private static void handleTransformationInput(Minecraft minecraft) {
        if (transformationPlayer != minecraft.player) {
            transformationPlayer = minecraft.player;
            wasTransformHeld = false;
            wasCharging = false;
        }

        var key = ModKeyMappings.SUPER_SAIYAN;
        boolean clicked = key.consumeClick();
        while (key.consumeClick()) {
            // Consume key repeat events so one press sends one activation.
        }
        boolean canUseKey = minecraft.screen == null && minecraft.player.isAlive();
        boolean held = canUseKey && key.isDown();
        if (!wasTransformHeld && canUseKey && clicked) {
            ClientPacketDistributor.sendToServer(new SuperSaiyanPayload(true));
            if (!held) {
                ClientPacketDistributor.sendToServer(new SuperSaiyanPayload(false));
            }
        } else if (wasTransformHeld && !held) {
            ClientPacketDistributor.sendToServer(new SuperSaiyanPayload(false));
        }
        wasTransformHeld = held;
    }
}
