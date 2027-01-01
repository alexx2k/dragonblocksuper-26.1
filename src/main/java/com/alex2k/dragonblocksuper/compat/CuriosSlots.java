package com.alex2k.dragonblocksuper.compat;

import com.alex2k.dragonblocksuper.item.ModItems;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.SlotResult;
import top.theillusivec4.curios.api.type.capability.ICurio;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

/**
 * The only class that knows Curios. Nothing but {@link Accessories} may mention it, or the game stops without Curios.
 * Which slots players have and what fits is in {@code data/dragonblocksuper/curios} and {@code data/curios/tags}.
 */
final class CuriosSlots {
    /** Goes on with a right click, and sounds as it does in an armour slot. */
    private static final ICurioItem WORN = new ICurioItem() {
        @Override
        public boolean canEquipFromUse(SlotContext slot, ItemStack stack) {
            // Sneaking turns a scouter to the other eye.
            return !slot.entity().isShiftKeyDown();
        }

        @Override
        public ICurio.SoundInfo getEquipSound(SlotContext slot, ItemStack stack) {
            var equippable = stack.get(DataComponents.EQUIPPABLE);
            return equippable == null ? ICurioItem.super.getEquipSound(slot, stack)
                    : new ICurio.SoundInfo(equippable.equipSound().value(), 1, 1);
        }
    };

    private CuriosSlots() {
    }

    static List<ItemStack> worn(LivingEntity entity, boolean shownOnly) {
        var curios = CuriosApi.getCuriosInventoryOrNull(entity);
        return curios == null ? List.of() : curios.findCurios(stack -> !stack.isEmpty()).stream()
                .filter(found -> !shownOnly || found.slotContext().visible()).map(SlotResult::stack).toList();
    }

    static void register() {
        CuriosApi.registerCurio(ModItems.WEIGHTED_TURTLE_SHELL.get(), WORN);
        ModItems.SCOUTERS.forEach(scouter -> CuriosApi.registerCurio(scouter.get(), WORN));
    }
}
