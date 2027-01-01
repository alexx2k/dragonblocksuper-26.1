package com.alex2k.dragonblocksuper.client.renderer;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.character.CharacterRenderer;
import com.alex2k.dragonblocksuper.client.character.DragonBallRenderer;
import com.alex2k.dragonblocksuper.client.ki.KiBurstRenderer;
import com.alex2k.dragonblocksuper.client.ki.KiProjectileRenderer;
import com.alex2k.dragonblocksuper.client.ki.KiWaveRenderer;
import com.alex2k.dragonblocksuper.entity.ModEntities;
import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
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
        event.registerEntityRenderer(ModEntities.BULMA.get(),
                context -> new CharacterRenderer<>(context, CharacterKind.BULMA));
        event.registerEntityRenderer(ModEntities.CHILD_GOKU.get(),
                context -> new CharacterRenderer<>(context, CharacterKind.CHILD_GOKU));
        ModEntities.CHARACTERS.forEach((kind, type) -> event.registerEntityRenderer(type.get(),
                context -> new CharacterRenderer<>(context, kind)));
        ModEntities.WILD.forEach((species, type) -> event.registerEntityRenderer(type.get(),
                context -> new CharacterRenderer<>(context, species.kind)));
        event.registerEntityRenderer(ModEntities.GRANDMA.get(), GrandmaRenderer::new);
        event.registerEntityRenderer(ModEntities.CAPSULE.get(), context -> new ThrownItemRenderer<>(context, 2.4F, true));
        event.registerEntityRenderer(ModEntities.RUBBLE.get(), context -> new ThrownItemRenderer<>(context, 2.4F, true));
        // The turtle still borrows the game's own turtle.
        event.registerEntityRenderer(ModEntities.TURTLE.get(), TurtleStandInRenderer::new);
        event.registerEntityRenderer(ModEntities.BEAR_THIEF.get(), BearThiefRenderer::new);
        event.registerEntityRenderer(
                ModEntities.KI_PROJECTILE.get(),
                KiProjectileRenderer::new
        );
        event.registerEntityRenderer(ModEntities.DRAGON_BALL.get(), DragonBallRenderer::new);
        event.registerEntityRenderer(ModEntities.KI_WAVE.get(), KiWaveRenderer::new);
        event.registerEntityRenderer(ModEntities.KI_BURST.get(), KiBurstRenderer::new);
    }
}
