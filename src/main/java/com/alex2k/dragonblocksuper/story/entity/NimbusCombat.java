package com.alex2k.dragonblocksuper.story.entity;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Cancel attacks before they consume ammunition, durability or give the player hit credit. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class NimbusCombat {
    private NimbusCombat() {
    }

    @SubscribeEvent
    public static void attack(AttackEntityEvent event) {
        if (event.getEntity().getVehicle() instanceof Nimbus) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void useWeapon(PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity().getVehicle() instanceof Nimbus) {
            var stack = event.getItemStack();
            if (stack.getItem() instanceof ProjectileItem || stack.getItem() instanceof ProjectileWeaponItem
                    || switch (stack.getUseAnimation()) {
                        case BOW, CROSSBOW, TRIDENT, SPEAR -> true;
                        default -> false;
                    }) {
                event.setCanceled(true);
            }
        }
    }
}
