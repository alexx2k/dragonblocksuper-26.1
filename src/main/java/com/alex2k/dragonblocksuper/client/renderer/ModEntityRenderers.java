package com.alex2k.dragonblocksuper.client.renderer;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.entity.ModEntities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

@EventBusSubscriber(
        modid = DragonBlockSuper.MODID,
        value = Dist.CLIENT
)
public class ModEntityRenderers {

    @SubscribeEvent
    public static void registerModels(ModelEvent.RegisterStandalone event) {
        SaibamanModelPart.registerAll(event);
        GokuModelPart.registerAll(event);
    }

    @SubscribeEvent
    public static void registerRenderers(
            EntityRenderersEvent.RegisterRenderers event
    ) {
        event.registerEntityRenderer(ModEntities.SAIBAMAN.get(), SaibamanRenderer::new);
        event.registerEntityRenderer(ModEntities.GOKU.get(), GokuRenderer::new);
        event.registerEntityRenderer(
                ModEntities.KI_PROJECTILE.get(),
                KiProjectileRenderer::new
        );
    }
}
