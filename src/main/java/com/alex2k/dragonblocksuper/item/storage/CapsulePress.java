package com.alex2k.dragonblocksuper.item.storage;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.menu.CapsuleStorageMenu;
import com.alex2k.dragonblocksuper.network.CapsulePressPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server side of using a capsule: the button is pressed first, then the storage opens. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class CapsulePress {

    /** Ticks from using the capsule to the button reaching the bottom. */
    public static final int OPEN_TICKS = 6;

    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    private record Pending(InteractionHand hand, ItemStack stack, int openAt) {
    }

    private CapsulePress() {
    }

    public static void begin(ServerPlayer player, InteractionHand hand) {
        if (PENDING.containsKey(player.getUUID())) {
            return;
        }

        PENDING.put(player.getUUID(),
                new Pending(hand, player.getItemInHand(hand), player.tickCount + OPEN_TICKS));
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                new CapsulePressPayload(player.getId(), hand == InteractionHand.OFF_HAND));
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        Pending pending = PENDING.get(player.getUUID());
        if (pending == null) {
            return;
        }

        // Putting the capsule away, dying or opening something else cancels the press.
        if (!player.isAlive() || player.isSpectator()
                || player.containerMenu != player.inventoryMenu
                || player.getItemInHand(pending.hand()) != pending.stack()
                || !(pending.stack().getItem() instanceof CapsuleStorageItem capsule)) {
            PENDING.remove(player.getUUID());
            return;
        }

        if (player.tickCount < pending.openAt()) {
            return;
        }

        PENDING.remove(player.getUUID());
        open(player, pending, capsule.size());
    }

    private static void open(ServerPlayer player, Pending pending, CapsuleSize size) {
        int lockedSlot = pending.hand() == InteractionHand.OFF_HAND
                ? net.minecraft.world.entity.player.Inventory.SLOT_OFFHAND
                : player.getInventory().getSelectedSlot();

        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.PLAYERS, 0.6F, 1.4F);

        player.openMenu(
                new SimpleMenuProvider(
                        (containerId, inventory, opener) -> new CapsuleStorageMenu(
                                containerId,
                                inventory,
                                new CapsuleStorageContainer(pending.stack(), size),
                                size,
                                lockedSlot),
                        pending.stack().getHoverName()),
                buffer -> {
                    buffer.writeEnum(size);
                    buffer.writeVarInt(lockedSlot);
                });
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        PENDING.remove(event.getEntity().getUUID());
    }
}
