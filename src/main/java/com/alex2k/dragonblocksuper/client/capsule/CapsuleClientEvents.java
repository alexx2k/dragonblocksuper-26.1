package com.alex2k.dragonblocksuper.client.capsule;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.item.ModItems;
import com.alex2k.dragonblocksuper.network.CapsulePressPayload;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterRangeSelectItemModelPropertyEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class CapsuleClientEvents {

    private CapsuleClientEvents() {
    }

    @SubscribeEvent
    public static void payloads(RegisterClientPayloadHandlersEvent event) {
        event.register(CapsulePressPayload.TYPE, CapsulePressAnimation::start);
    }

    @SubscribeEvent
    public static void itemProperty(RegisterRangeSelectItemModelPropertyEvent event) {
        event.register(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "capsule_press"),
                CapsulePressProperty.MAP_CODEC);
    }

    @SubscribeEvent
    public static void armPose(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel.@Nullable ArmPose getArmPose(
                    LivingEntity entity, InteractionHand hand, ItemStack stack) {
                var frame = CapsulePressAnimation.frame(entity, CapsulePressAnimation.partialTick());
                return frame != null && frame.hand() == hand ? CapsulePressPose.PROXY.getValue() : null;
            }
        }, ModItems.CAPSULE_STORAGE_SMALL, ModItems.CAPSULE_STORAGE_MEDIUM, ModItems.CAPSULE_STORAGE_LARGE);
    }

    @SubscribeEvent
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void renderState(RegisterRenderStateModifiersEvent event) {
        // Passed raw: the typed form rejects AvatarRenderer's two-part entity bound at startup.
        event.registerEntityModifier(
                (Class) AvatarRenderer.class,
                (Entity entity, EntityRenderState renderState) -> {
                    if (!(entity instanceof Avatar player) || !(renderState instanceof AvatarRenderState state)) {
                        return;
                    }
                    var frame = CapsulePressAnimation.frame(player, state.partialTick);
                    state.setRenderData(CapsulePressPose.FRAME, frame);
                    if (frame == null) {
                        return;
                    }

                    // The pressing hand is empty while it does so.
                    HumanoidArm holding = frame.hand() == InteractionHand.MAIN_HAND
                            ? player.getMainArm()
                            : player.getMainArm().getOpposite();
                    if (frame.raise() > 0.5F) {
                        (holding == HumanoidArm.RIGHT ? state.leftHandItemState : state.rightHandItemState).clear();
                    }
                });
    }

    @SubscribeEvent
    public static void renderHand(RenderHandEvent event) {
        CapsuleFirstPerson.render(event);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        CapsulePressAnimation.clear();
    }
}
