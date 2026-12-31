package com.alex2k.dragonblocksuper.menu;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModMenus {

    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, DragonBlockSuper.MODID);

    public static final Supplier<MenuType<CapsuleStorageMenu>> CAPSULE_STORAGE =
            MENUS.register(
                    "capsule_storage",
                    () -> IMenuTypeExtension.create(CapsuleStorageMenu::new)
            );

}