package com.alex2k.dragonblocksuper.entity;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.entity.ki.KiProjectileEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModEntities {

    public static final DeferredRegister.Entities ENTITY_TYPES =
            DeferredRegister.createEntities(DragonBlockSuper.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<KiProjectileEntity>>
            KI_PROJECTILE = ENTITY_TYPES.registerEntityType(
            "ki_projectile",
            KiProjectileEntity::new,
            MobCategory.MISC,
            builder -> builder
                    .sized(0.4F, 0.4F)
                    .clientTrackingRange(8)
                    .updateInterval(1)
    );
}