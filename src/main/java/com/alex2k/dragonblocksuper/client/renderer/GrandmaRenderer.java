package com.alex2k.dragonblocksuper.client.renderer;

import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.VillagerRenderState;
import net.minecraft.resources.Identifier;

/** Grandma Paozu uses the game's villager appearance without trades or village AI. */
public final class GrandmaRenderer extends MobRenderer<StoryNpc, VillagerRenderState, VillagerModel> {
    public GrandmaRenderer(EntityRendererProvider.Context context) {
        super(context, new VillagerModel(context.bakeLayer(ModelLayers.VILLAGER)), 0.5F);
    }

    @Override
    public VillagerRenderState createRenderState() {
        return new VillagerRenderState();
    }

    @Override
    public Identifier getTextureLocation(VillagerRenderState state) {
        return Identifier.withDefaultNamespace("textures/entity/villager/villager.png");
    }
}
