package com.alex2k.dragonblocksuper.client.renderer;

import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import net.minecraft.client.model.animal.turtle.AdultTurtleModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.TurtleRenderState;
import net.minecraft.resources.Identifier;

/** The lost turtle looks like the game's own turtle. */
public final class TurtleStandInRenderer extends MobRenderer<StoryNpc, TurtleRenderState, AdultTurtleModel> {
    private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/entity/turtle/turtle.png");

    public TurtleStandInRenderer(EntityRendererProvider.Context context) {
        super(context, new AdultTurtleModel(context.bakeLayer(ModelLayers.TURTLE)), 0.7F);
    }

    @Override
    public TurtleRenderState createRenderState() {
        return new TurtleRenderState();
    }

    @Override
    public void extractRenderState(StoryNpc entity, TurtleRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.isOnLand = !entity.isInWater() && entity.onGround();
    }

    @Override
    public Identifier getTextureLocation(TurtleRenderState state) {
        return TEXTURE;
    }
}
