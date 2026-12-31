package com.alex2k.dragonblocksuper.client.input;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.FormRadialScreen;
import com.alex2k.dragonblocksuper.client.screen.CharacterScreen;
import com.alex2k.dragonblocksuper.network.ChargingPayload;
import com.alex2k.dragonblocksuper.network.PowerControlPayload;
import com.alex2k.dragonblocksuper.network.PowerControlPayload.Action;
import com.alex2k.dragonblocksuper.network.SuperSaiyanPayload;
import com.alex2k.dragonblocksuper.network.UseTechniquePayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public class ClientInputHandler {
    private static LocalPlayer inputPlayer;
    private static boolean wasCharging;
    private static boolean wasTransformHeld;
    private static Action heldRelease;
    private static int nextReleaseTick;

    /** Whether this client is currently asking to charge Ki. The HUD uses it for feedback only. */
    public static boolean isCharging() {
        return wasCharging;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (inputPlayer != minecraft.player) {
            inputPlayer = minecraft.player;
            wasCharging = false;
            wasTransformHeld = false;
            heldRelease = null;
        }
        if (inputPlayer == null) {
            return;
        }

        boolean openForms = consumePress(ModKeyMappings.OPEN_FORM_MENU);
        boolean openProfile = consumePress(ModKeyMappings.OPEN_CHARACTER_SCREEN);
        if (minecraft.screen == null && inputPlayer.isAlive() && !inputPlayer.isSpectator()) {
            if (openForms) {
                minecraft.setScreen(new FormRadialScreen());
            } else if (openProfile) {
                minecraft.setScreen(new CharacterScreen());
            }
        }

        boolean canFight = minecraft.screen == null && inputPlayer.isAlive() && !inputPlayer.isSpectator();
        boolean charging = canFight && ModKeyMappings.CHARGE_KI.isDown();
        if (charging != wasCharging) {
            ClientPacketDistributor.sendToServer(new ChargingPayload(charging));
            wasCharging = charging;
        }

        handleReleaseInput(canFight && !charging, canFight);
        handleTransformationInput(canFight);
        if (consumePress(ModKeyMappings.USE_TECHNIQUE_1) && canFight) {
            ClientPacketDistributor.sendToServer(new UseTechniquePayload(0));
        }
    }

    private static void handleReleaseInput(boolean canAdjust, boolean canFight) {
        boolean descend = consumePress(ModKeyMappings.DESCEND);
        boolean lower = consumePress(ModKeyMappings.LOWER_RELEASE) || ModKeyMappings.LOWER_RELEASE.isDown();
        boolean raise = consumePress(ModKeyMappings.RAISE_RELEASE) || ModKeyMappings.RAISE_RELEASE.isDown();
        if (descend && canFight) {
            ClientPacketDistributor.sendToServer(new PowerControlPayload(Action.DESCEND));
            nextReleaseTick = inputPlayer.tickCount + 20;
            return;
        }

        Action action = null;
        if (canAdjust) {
            if (lower) {
                action = Action.LOWER;
            } else if (raise) {
                action = Action.RAISE;
            }
        }
        if (action != null && (action != heldRelease || inputPlayer.tickCount >= nextReleaseTick)) {
            ClientPacketDistributor.sendToServer(new PowerControlPayload(action));
            nextReleaseTick = inputPlayer.tickCount + 20;
        }
        heldRelease = action;
    }

    private static void handleTransformationInput(boolean canFight) {
        var key = ModKeyMappings.SUPER_SAIYAN;
        boolean clicked = consumePress(key);
        boolean held = canFight && key.isDown();
        if (!wasTransformHeld && canFight && clicked) {
            ClientPacketDistributor.sendToServer(new SuperSaiyanPayload(true));
            if (!held) {
                ClientPacketDistributor.sendToServer(new SuperSaiyanPayload(false));
            }
        } else if (wasTransformHeld && !held) {
            ClientPacketDistributor.sendToServer(new SuperSaiyanPayload(false));
        }
        wasTransformHeld = held;
    }

    private static boolean consumePress(KeyMapping key) {
        boolean pressed = false;
        while (key.consumeClick()) {
            pressed = true;
        }
        return pressed;
    }
}
