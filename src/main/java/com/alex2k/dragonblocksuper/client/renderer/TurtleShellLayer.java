package com.alex2k.dragonblocksuper.client.renderer;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.character.CharacterMesh;
import com.alex2k.dragonblocksuper.compat.Accessories;
import com.alex2k.dragonblocksuper.item.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Roshi's turtle shell on a player's back, with straps over the shoulders. */
@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class TurtleShellLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public static final ContextKey<Boolean> WORN = new ContextKey<>(id("turtle_shell"));

    private static final Identifier MESH = id("models/entity/player/turtle_shell.mesh");
    private static final Identifier TEXTURE = id("textures/entity/player/turtle_shell.png");
    private static final float PIXEL = 1 / 16.0F;
    /** A chestplate stands out this far all around the body, which is 8 by 4 pixels. */
    private static final float PLATE = 1;

    private static @Nullable CharacterMesh mesh;

    private TurtleShellLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, path);
    }

    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        mesh = null;
        try (var stream = Minecraft.getInstance().getResourceManager().open(MESH)) {
            mesh = CharacterMesh.read(stream);
        } catch (IOException exception) {
            DragonBlockSuper.LOGGER.error("Couldn't read the turtle shell model", exception);
        }
        for (var skin : event.getSkins()) {
            var renderer = event.getPlayerRenderer(skin);
            if (renderer != null) {
                renderer.addLayer(new TurtleShellLayer(renderer));
            }
        }
    }

    /** Whether to draw one. Wings need the whole back for themselves. */
    public static boolean isWorn(AbstractClientPlayer player) {
        var chest = player.getItemBySlot(EquipmentSlot.CHEST);
        return chest.is(ModItems.WEIGHTED_TURTLE_SHELL) || !chest.has(DataComponents.GLIDER)
                && Accessories.shown(player).stream().anyMatch(stack -> stack.is(ModItems.WEIGHTED_TURTLE_SHELL));
    }

    static boolean isShown(AvatarRenderState state) {
        return Boolean.TRUE.equals(state.getRenderData(WORN));
    }

    /** How far the shell stands out of the back, in blocks. Height grows downward, with the neck at zero. */
    static float height(float x, float y) {
        float across = x / (5.6F * PIXEL);
        float along = (y - 6.7F * PIXEL) / (6.9F * PIXEL);
        float round = Mth.clamp(1 - across * across * across * across - along * along * along * along, 0, 1);
        return 4.4F * PIXEL * Mth.sqrt(round);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state,
                       float yRot, float xRot) {
        if (state.isInvisible || !isShown(state) || mesh == null) {
            return;
        }
        boolean plate = HumanoidArmorLayer.shouldRender(state.chestEquipment, EquipmentSlot.CHEST);
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0);
        poseStack.pushPose();
        getParentModel().root().translateAndRotate(poseStack);
        getParentModel().body.translateAndRotate(poseStack);
        var shape = mesh;
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TEXTURE), (pose, buffer) -> {
            for (var part : shape.parts) {
                // Straps go around a chestplate, and the shell just moves out.
                boolean straps = part.name().equals("straps");
                draw(part, pose, buffer, light, overlay, plate && straps ? 1 + PLATE / 4 : 1,
                        plate && straps ? 1 + PLATE / 2 : 1, plate && !straps ? PLATE * PIXEL : 0);
            }
        });
        poseStack.popPose();
    }

    /** The mesh has the neck at zero, Y up and Z forward. The model has Y down and Z to the back. */
    private static void draw(CharacterMesh.Part part, PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay,
                             float width, float depth, float back) {
        var corner = new Vector3f();
        var normal = new Vector3f();
        float[] corners = part.corners();
        for (int c = 0; c < corners.length; c += 5) {
            int quad = c / CharacterMesh.FLOATS_PER_QUAD;
            pose.pose().transformPosition(corners[c] * width, -corners[c + 1], back - corners[c + 2] * depth, corner);
            normal.set(part.normals()[quad * 3], -part.normals()[quad * 3 + 1], -part.normals()[quad * 3 + 2])
                    .mul(pose.normal()).normalize();
            buffer.addVertex(corner.x, corner.y, corner.z, 0xFFFFFFFF, corners[c + 3], corners[c + 4], overlay, light,
                    normal.x, normal.y, normal.z);
        }
    }
}
