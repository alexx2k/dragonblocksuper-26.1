package com.alex2k.dragonblocksuper.compat;

import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/** What is worn in the extra slots of the Curios mod. Everything here is empty without it, so the mod never needs it. */
public final class Accessories {
    private static final boolean CURIOS = ModList.get().isLoaded("curios");

    private Accessories() {
    }

    public static List<ItemStack> worn(LivingEntity entity) {
        return CURIOS ? CuriosSlots.worn(entity, false) : List.of();
    }

    /** Only what the wearer did not hide with the eye button of its slot. */
    public static List<ItemStack> shown(LivingEntity entity) {
        return CURIOS ? CuriosSlots.worn(entity, true) : List.of();
    }

    /** During common setup. */
    public static void register() {
        if (CURIOS) {
            CuriosSlots.register();
        }
    }
}
