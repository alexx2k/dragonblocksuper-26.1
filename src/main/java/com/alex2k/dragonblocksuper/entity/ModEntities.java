package com.alex2k.dragonblocksuper.entity;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.entity.ki.KiProjectileEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModEntities {

    public static final DeferredRegister.Entities ENTITY_TYPES =
            DeferredRegister.createEntities(DragonBlockSuper.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<GokuEntity>> GOKU =
            ENTITY_TYPES.registerEntityType(
                    "goku", GokuEntity::new, MobCategory.MISC,
                    builder -> builder.sized(0.7F, 2.36F).eyeHeight(1.75F).clientTrackingRange(8)
            );

    public static final DeferredHolder<EntityType<?>, EntityType<SaibamanEntity>> SAIBAMAN =
            ENTITY_TYPES.registerEntityType(
                    "saibaman", SaibamanEntity::new, MobCategory.MONSTER,
                    builder -> builder.sized(0.5F, 1.15F).eyeHeight(0.98F).clientTrackingRange(8)
            );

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

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(SAIBAMAN.get(), SaibamanEntity.createAttributes().build());
        event.put(GOKU.get(), Mob.createMobAttributes().build());
    }
}
