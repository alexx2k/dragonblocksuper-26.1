package com.alex2k.dragonblocksuper.client.input;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.FormRadialScreen;
import com.alex2k.dragonblocksuper.client.combat.LockOn;
import com.alex2k.dragonblocksuper.client.data.ClientPlayerData;
import com.alex2k.dragonblocksuper.client.form.AwakeningScene;
import com.alex2k.dragonblocksuper.client.screen.CharacterScreen;
import com.alex2k.dragonblocksuper.client.sense.SenseHud;
import com.alex2k.dragonblocksuper.move.MoveBook;
import com.alex2k.dragonblocksuper.move.MoveCast;
import com.alex2k.dragonblocksuper.move.MoveCasting;
import com.alex2k.dragonblocksuper.network.ChargingPayload;
import com.alex2k.dragonblocksuper.network.DodgePayload;
import com.alex2k.dragonblocksuper.network.FireMovePayload;
import com.alex2k.dragonblocksuper.network.GuardPayload;
import com.alex2k.dragonblocksuper.network.MoveActionPayload;
import com.alex2k.dragonblocksuper.network.PowerControlPayload.Action;
import com.alex2k.dragonblocksuper.network.PowerControlPayload;
import com.alex2k.dragonblocksuper.network.SuperSaiyanPayload;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public class ClientInputHandler {
    private static LocalPlayer inputPlayer;
    private static boolean chargeHeld;
    private static boolean wasCharging;
    private static boolean wasBlocking;
    private static boolean wasTransformHeld;
    private static Action heldRelease;
    private static int nextReleaseTick;
    private static boolean fireHeld;
    /** Whether the server has begun charging for the press being held. */
    private static boolean fireAnswered;
    private static int nextFireTick;

    /** Whether this client is currently asking to charge Ki. The HUD uses it for feedback only. */
    public static boolean isCharging() {
        return wasCharging;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (inputPlayer != minecraft.player) {
            inputPlayer = minecraft.player;
            chargeHeld = false;
            wasCharging = false;
            wasBlocking = false;
            wasTransformHeld = false;
            heldRelease = null;
            fireHeld = false;
        }
        if (inputPlayer == null) {
            return;
        }

        // Keys wait while the player watches themselves.
        boolean free = minecraft.screen == null && inputPlayer.isAlive() && !inputPlayer.isSpectator()
                && !AwakeningScene.isPlaying();
        boolean openForms = consumePress(ModKeyMappings.OPEN_FORM_MENU);
        boolean openProfile = consumePress(ModKeyMappings.OPEN_CHARACTER_SCREEN);
        if (free) {
            if (openForms) {
                minecraft.setScreen(new FormRadialScreen());
            } else if (openProfile) {
                minecraft.setScreen(new CharacterScreen());
            }
        }

        boolean blocking = free && ModKeyMappings.BLOCK.isDown() && Abilities.has(inputPlayer, Abilities.BLOCK);
        if (blocking != wasBlocking) {
            ClientPacketDistributor.sendToServer(new GuardPayload(blocking));
            wasBlocking = blocking;
        }
        boolean charging = isChargeHeld(free) && !blocking;
        if (charging != wasCharging) {
            ClientPacketDistributor.sendToServer(new ChargingPayload(charging));
            wasCharging = charging;
        }

        handleReleaseInput(free && !charging, free);
        handleTransformationInput(free);
        if (consumePress(ModKeyMappings.DODGE) && free && Abilities.has(inputPlayer, Abilities.DODGE)) {
            ClientPacketDistributor.sendToServer(new DodgePayload());
        }
        if (consumePress(ModKeyMappings.LOCK_ON) && free) {
            LockOn.toggle(inputPlayer);
        }
        if (consumePress(ModKeyMappings.KI_SENSE) && free && Abilities.has(inputPlayer, Abilities.KI_SENSE)) {
            SenseHud.toggle(inputPlayer);
        }
        handleMoveSlots(free);
        handleFireInput(free && !blocking);
    }

    /** Ctrl is also the sprint key, so while running these still pick from the hotbar as in vanilla. */
    private static void handleMoveSlots(boolean canFight) {
        for (int slot = 0; slot < MoveBook.SLOTS; slot++) {
            var key = ModKeyMappings.MOVE_SLOTS.get(slot);
            if (!consumePress(key) || !canFight) {
                continue;
            }
            var hotbar = Minecraft.getInstance().options.keyHotbarSlots[slot];
            if (inputPlayer.isSprinting() && hotbar.getKey().equals(key.getKey())) {
                inputPlayer.getInventory().setSelectedSlot(slot);
                continue;
            }
            var move = MoveCasting.book(inputPlayer).inSlot(slot);
            Minecraft.getInstance().gui.setOverlayMessage(move.isPresent()
                    ? Component.translatable("hud.dragonblocksuper.move_selected", slot + 1, move.get().displayName())
                    : Component.translatable("hud.dragonblocksuper.move_empty", slot + 1), false);
            if (move.isPresent()) {
                ClientPacketDistributor.sendToServer(
                        new MoveActionPayload(MoveActionPayload.Action.SELECT, 0, slot));
            }
        }
    }

    /** Hold to charge, let go to fire. Held during a cooldown, it starts as soon as that is over. */
    private static void handleFireInput(boolean canFire) {
        var key = ModKeyMappings.USE_TECHNIQUE_1;
        boolean clicked = consumePress(key);
        // Only pressing it needs the modifier. Letting go of Ctrl must not fire early.
        boolean held = canFire && (key.isDown() || fireHeld && isPhysicallyDown(key));
        var cast = MoveCasting.cast(inputPlayer);
        if (canFire && clicked && !fireHeld) {
            ClientPacketDistributor.sendToServer(new FireMovePayload(true));
            fireAnswered = false;
            nextFireTick = inputPlayer.tickCount + 5;
            if (!held) {
                ClientPacketDistributor.sendToServer(new FireMovePayload(false));
            }
        } else if (fireHeld && !held) {
            ClientPacketDistributor.sendToServer(new FireMovePayload(false));
        } else if (held) {
            fireAnswered |= cast.phase() == MoveCast.Phase.CHARGING && cast.charge() > 0;
            if (!fireAnswered && inputPlayer.tickCount >= nextFireTick && readyToFire(cast)) {
                ClientPacketDistributor.sendToServer(new FireMovePayload(true));
                nextFireTick = inputPlayer.tickCount + 5;
            }
        }
        fireHeld = held;
    }

    /** Only decides whether asking again is worth it. The server has the last word. */
    private static boolean readyToFire(MoveCast cast) {
        var own = MoveCasting.book(inputPlayer).current().orElse(null);
        if (own == null || cast.phase() == MoveCast.Phase.CHARGING || MoveCasting.holdsBack(inputPlayer)) {
            return false;
        }
        var cooldown = MoveCasting.cooldowns(inputPlayer).get(own.move());
        var stats = ClientPlayerData.moveStats(own);
        return (cooldown == null || inputPlayer.level().getGameTime() >= cooldown.readyAt())
                && stats != null && ClientPlayerData.getCurrentKi() >= stats.kiCost();
    }

    private static boolean isPhysicallyDown(KeyMapping mapping) {
        var key = mapping.getKey();
        var window = Minecraft.getInstance().getWindow();
        return key.getValue() >= 0 && switch (key.getType()) {
            case KEYSYM -> InputConstants.isKeyDown(window, key.getValue());
            case MOUSE -> GLFW.glfwGetMouseButton(window.handle(), key.getValue()) == GLFW.GLFW_PRESS;
            case SCANCODE -> false;
        };
    }

    /**
     * Lowering power shares the charge key, with a modifier that is also the sprint key. While sprinting, on foot or in
     * the air, the key charges: that is needed far more often.
     */
    private static boolean isChargeHeld(boolean canFight) {
        var charge = ModKeyMappings.CHARGE_KI;
        var lower = ModKeyMappings.LOWER_RELEASE;
        if (!canFight) {
            chargeHeld = false;
        } else if (charge.isDown()
                || lower.isDown() && lower.getKey().equals(charge.getKey()) && inputPlayer.isSprinting()) {
            chargeHeld = true;
        } else if (chargeHeld) {
            // Letting go of sprint must not interrupt a charge while its own key is still down.
            var key = charge.getKey();
            chargeHeld = key.getType() == InputConstants.Type.KEYSYM && key.getValue() >= 0
                    && InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), key.getValue());
        }
        return chargeHeld;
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
