package com.alex2k.dragonblocksuper.client.renderer;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.form.PlayerForm;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class PlayerHairLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** Lets the character creator show a hair colour the player has not chosen yet. */
    public static final ContextKey<Integer> PREVIEW_COLOR =
            new ContextKey<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "preview_hair_color"));
    private static final Identifier TINT_TEXTURE =
            Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "textures/entity/player/hair_tint.png");
    private static final Identifier BASE_HAIR =
            Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "models/entity/player/spiky.mesh");
    private static final Map<Identifier, List<Triangle>> HAIR_MODELS = new HashMap<>();

    private PlayerHairLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        HAIR_MODELS.clear();
        for (var skin : event.getSkins()) {
            var renderer = event.getPlayerRenderer(skin);
            if (renderer != null) {
                renderer.addLayer(new PlayerHairLayer(renderer));
            }
        }
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state,
                       float yRot, float xRot) {
        if (state.isInvisible || state.isInvisibleToPlayer) {
            return;
        }
        var level = Minecraft.getInstance().level;
        CharacterAppearance appearance = CharacterAppearance.DEFAULT;
        PlayerForm form = null;
        if (level != null && level.getEntity(state.id) instanceof AbstractClientPlayer player) {
            appearance = player.getExistingData(ModAttachments.CHARACTER_APPEARANCE).orElse(appearance);
            form = PlayerForms.active(player).orElse(null);
        }
        Identifier formMesh = form == null ? null : form.hairMesh();
        List<Triangle> transformedHair = formMesh == null ? List.of()
                : HAIR_MODELS.computeIfAbsent(formMesh, PlayerHairLayer::loadMesh);
        List<Triangle> mesh = transformedHair.isEmpty()
                ? HAIR_MODELS.computeIfAbsent(BASE_HAIR, PlayerHairLayer::loadMesh) : transformedHair;
        int color = transformedHair.isEmpty() ? appearance.hairColor() : form.hairColor();
        Integer preview = state.getRenderData(PREVIEW_COLOR);
        if (preview != null) {
            color = preview;
        }
        int tint = color;
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);

        poseStack.pushPose();
        getParentModel().root().translateAndRotate(poseStack);
        getParentModel().head.translateAndRotate(poseStack);
        collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(TINT_TEXTURE), (pose, buffer) -> {
            for (Triangle face : mesh) {
                vertex(buffer, pose, face.a(), HairShading.color(tint, face.a(), face.normal()),
                        light, overlay);
                vertex(buffer, pose, face.b(), HairShading.color(tint, face.b(), face.normal()),
                        light, overlay);
                vertex(buffer, pose, face.c(), HairShading.color(tint, face.c(), face.normal()),
                        light, overlay);
                // The entity pipeline consumes quads. Repeat the last corner for this triangle.
                vertex(buffer, pose, face.c(), HairShading.color(tint, face.c(), face.normal()),
                        light, overlay);
            }
        });
        poseStack.popPose();
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, Vector3f vertex,
                               int color, int light, int overlay) {
        buffer.addVertex(pose, vertex.x, vertex.y, vertex.z).setColor(color).setUv(0.5F, 0.5F)
                .setOverlay(overlay).setLight(light)
                // HairShading does the shading. Pointing every normal up stops entity lighting muddying it.
                .setNormal(pose, 0.0F, -1.0F, 0.0F);
    }

    private static List<Triangle> loadMesh(Identifier path) {
        // The Blender export stores a face count followed by three XYZ vectors per triangle.
        try (DataInputStream input = new DataInputStream(Minecraft.getInstance().getResourceManager().open(path))) {
            int faceCount = input.readInt();
            if (faceCount < 0 || faceCount > 65536) {
                throw new IOException("Invalid triangle count " + faceCount);
            }
            var faces = new ArrayList<Triangle>(faceCount);
            for (int index = 0; index < faceCount; index++) {
                Vector3f a = readVertex(input);
                Vector3f b = readVertex(input);
                Vector3f c = readVertex(input);
                Vector3f normal = b.sub(a, new Vector3f()).cross(c.sub(a, new Vector3f())).normalize();
                faces.add(new Triangle(a, b, c, normal));
            }
            return List.copyOf(faces);
        } catch (IOException exception) {
            DragonBlockSuper.LOGGER.warn("Couldn't read hair model {}", path, exception);
            return List.of();
        }
    }

    private static Vector3f readVertex(DataInputStream input) throws IOException {
        return new Vector3f(input.readFloat(), input.readFloat(), input.readFloat());
    }

    private record Triangle(Vector3f a, Vector3f b, Vector3f c, Vector3f normal) {}
}
