package com.example.exampleaddon;

import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Only loaded on a client. A dedicated server would crash on the classes used here. */
@Mod(value = ExampleAddon.MODID, dist = Dist.CLIENT)
public final class ExampleClient {
    public ExampleClient(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerEntityRenderer(ExampleStory.HERMIT.get(), HermitRenderer::new));
    }

    /** The hermit borrows the villager's model. Bring your own model and texture here. */
    private static final class HermitRenderer extends MobRenderer<StoryNpc, VillagerRenderState, VillagerModel> {
        private static final Identifier TEXTURE =
                Identifier.withDefaultNamespace("textures/entity/wandering_trader/wandering_trader.png");

        HermitRenderer(EntityRendererProvider.Context context) {
            super(context, new VillagerModel(context.bakeLayer(ModelLayers.WANDERING_TRADER)), 0.5F);
        }

        @Override
        public VillagerRenderState createRenderState() {
            return new VillagerRenderState();
        }

        @Override
        public Identifier getTextureLocation(VillagerRenderState state) {
            return TEXTURE;
        }
    }
}
