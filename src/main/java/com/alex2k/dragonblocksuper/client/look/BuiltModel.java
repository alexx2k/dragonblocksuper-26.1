package com.alex2k.dragonblocksuper.client.look;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The player's model with arms, chest and legs as strong as their character. It takes over the parts of the model it
 * replaces, so whatever others added to those stays. Armour gets the same treatment and always fits.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class BuiltModel extends PlayerModel {
    private final boolean slim;

    private BuiltModel(PlayerModel model, boolean slim) {
        super(model.root(), slim);
        this.slim = slim;
    }

    /** First, so every layer that asks for the model gets this one. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void replace(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            var renderer = event.getPlayerRenderer(skin);
            if (renderer == null || renderer.getModel().getClass() != PlayerModel.class) {
                continue; // Another mod has a model of its own. Better no build than a broken player.
            }
            boolean slim = skin == PlayerModelType.SLIM;
            renderer.model = new BuiltModel(renderer.getModel(), slim);
            for (var layer : renderer.layers) {
                if (layer instanceof HumanoidArmorLayer armor) {
                    armor.modelSet = built(armor.modelSet, slim);
                    armor.babyModelSet = built(armor.babyModelSet, slim);
                }
            }
        }
    }

    private static ArmorModelSet<HumanoidModel<?>> built(ArmorModelSet<HumanoidModel<?>> armor, boolean slim) {
        return armor.map(model -> model.getClass() == PlayerModel.class ? new BuiltModel((PlayerModel) model, slim) : model);
    }

    @Override
    public void setupAnim(AvatarRenderState state) {
        super.setupAnim(state);
        BodyShape.of(state).apply(this);
    }

    /** What is held keeps its own size. */
    @Override
    public void translateToHand(AvatarRenderState state, HumanoidArm arm, PoseStack pose) {
        var part = getArm(arm);
        float width = part.xScale;
        float depth = part.zScale;
        part.xScale = part.zScale = 1;
        super.translateToHand(state, arm, pose);
        part.xScale = width;
        part.zScale = depth;
        // The middle of the hand moved out a little.
        float middle = slim ? 0.5F : 1;
        pose.translate((arm == HumanoidArm.RIGHT ? -1 : 1) * middle * (width - 1) / 16, 0, 0);
    }
}
