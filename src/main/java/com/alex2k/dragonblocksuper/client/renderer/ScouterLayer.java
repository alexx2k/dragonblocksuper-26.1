package com.alex2k.dragonblocksuper.client.renderer;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.compat.Accessories;
import com.alex2k.dragonblocksuper.item.ScouterItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** A scouter in a slot of Curios. The game itself draws one in the helmet slot. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class ScouterLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final ContextKey<ItemStackRenderState> SCOUTER =
            new ContextKey<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "scouter"));
    /** Around a helmet, which stands out from the head by one of four pixels. */
    private static final float OVER_HELMET = 1.2F;

    private ScouterLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            var renderer = event.getPlayerRenderer(skin);
            if (renderer != null) {
                renderer.addLayer(new ScouterLayer(renderer));
            }
        }
    }

    public static void extract(AbstractClientPlayer player, AvatarRenderState state) {
        if (player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof ScouterItem) {
            return;
        }
        Accessories.shown(player).stream().filter(stack -> stack.getItem() instanceof ScouterItem).findFirst()
                .ifPresent(stack -> {
                    var model = new ItemStackRenderState();
                    Minecraft.getInstance().getItemModelResolver()
                            .updateForLiving(model, stack, ItemDisplayContext.HEAD, player);
                    state.setRenderData(SCOUTER, model);
                });
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state,
                       float yRot, float xRot) {
        var model = state.getRenderData(SCOUTER);
        if (model == null || model.isEmpty() || state.isInvisible) {
            return;
        }
        poseStack.pushPose();
        getParentModel().root().translateAndRotate(poseStack);
        getParentModel().translateToHead(poseStack);
        if (HumanoidArmorLayer.shouldRender(state.headEquipment, EquipmentSlot.HEAD)) {
            poseStack.scale(OVER_HELMET, 1, OVER_HELMET);
        }
        CustomHeadLayer.translateToHead(poseStack, CustomHeadLayer.Transforms.DEFAULT);
        model.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
    }
}
