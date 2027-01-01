package com.alex2k.dragonblocksuper.client.renderer;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.client.look.HairChange;
import com.alex2k.dragonblocksuper.client.look.PlayerLooks;
import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import com.alex2k.dragonblocksuper.player.data.CharacterParts;
import com.alex2k.dragonblocksuper.player.form.PlayerForm;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = DragonBlockSuper.MODID, value = Dist.CLIENT)
public final class PlayerHairLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier TINT_TEXTURE =
            Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "textures/entity/player/hair_tint.png");
    private static final String HAIR_FOLDER = "models/entity/player/";
    private static final String MESH = ".mesh";
    /** Hair starts to follow the body here, just under the jaw, and does so fully a head's height below. */
    private static final float FOLLOWS_FROM = -2.0F / 16;
    private static final float FOLLOWS_FULLY = 4.0F / 16;
    private static final Map<Identifier, Hair> HAIR_MODELS = new HashMap<>();

    private PlayerHairLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        HAIR_MODELS.clear();
        HairMorph.clear();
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
        var shown = state.getRenderData(PlayerLooks.SHOWN);
        CharacterAppearance appearance = shown == null ? CharacterAppearance.DEFAULT : shown.appearance();
        PlayerForm form = shown == null ? null : shown.form();
        if (CharacterParts.BALD.equals(appearance.hairStyle())) {
            return;
        }
        Hair hair = hair(form, appearance);
        int tint = tint(form, appearance);
        HairFit fit = HairFit.of(state);
        HairChange change = shown == null ? null : shown.change();
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);

        poseStack.pushPose();
        getParentModel().root().translateAndRotate(poseStack);
        Matrix4f head = placed(getParentModel().head);
        // Long hair hangs from the head but rests on the back, so it must not swing through the body with every look.
        // It lifts a little when running, as a cape does.
        Matrix4f body = placed(getParentModel().body)
                .rotateX(Mth.clamp(state.capeLean * 0.35F, 0, 28) * Mth.DEG_TO_RAD);
        collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(TINT_TEXTURE), (pose, buffer) -> {
            if (change != null) {
                var before = hair(change.from(), appearance);
                new HairMorph(change, tint(change.from(), appearance), tint, before.isLong() || hair.isLong(),
                        (corner, color, isLong) -> vertex(buffer, pose, place(fit.fit(corner), head, body, isLong), color, light,
                                overlay)).draw(before, hair);
                return;
            }
            for (Triangle face : hair.faces()) {
                Vector3f a = place(fit.fit(face.a()), head, body, hair.isLong());
                Vector3f b = place(fit.fit(face.b()), head, body, hair.isLong());
                Vector3f c = place(fit.fit(face.c()), head, body, hair.isLong());
                vertex(buffer, pose, a, HairShading.color(tint, face.a(), face.normal()), light, overlay);
                vertex(buffer, pose, b, HairShading.color(tint, face.b(), face.normal()), light, overlay);
                int last = HairShading.color(tint, face.c(), face.normal());
                vertex(buffer, pose, c, last, light, overlay);
                // The entity pipeline consumes quads. Repeat the last corner for this triangle.
                vertex(buffer, pose, c, last, light, overlay);
            }
        });
        poseStack.popPose();
    }

    private static Matrix4f placed(ModelPart part) {
        var pose = new PoseStack();
        part.translateAndRotate(pose);
        return new Matrix4f(pose.last().pose());
    }

    /** Model height grows downward, with the neck at zero. */
    private static Vector3f place(Vector3f point, Matrix4f head, Matrix4f body, boolean isLong) {
        Vector3f onHead = head.transformPosition(point, new Vector3f());
        float follow = !isLong || point.z < 0 ? 0
                : Mth.clamp((point.y - FOLLOWS_FROM) / (FOLLOWS_FULLY - FOLLOWS_FROM), 0, 1);
        if (follow > 0) {
            onHead.lerp(body.transformPosition(point, new Vector3f()), follow * follow * (3 - 2 * follow));
        }
        return onHead;
    }

    /** A form without hair of its own leaves the player's. */
    private static Hair hair(@Nullable PlayerForm form, CharacterAppearance appearance) {
        Hair transformed = form == null || form.hairMesh() == null ? Hair.NONE
                : transformedHair(form.hairMesh(), appearance.hairStyle());
        return transformed.faces().isEmpty() ? ownHair(appearance.hairStyle()) : transformed;
    }

    private static int tint(@Nullable PlayerForm form, CharacterAppearance appearance) {
        return form == null || form.hairMesh() == null
                || transformedHair(form.hairMesh(), appearance.hairStyle()).faces().isEmpty()
                ? appearance.hairColor() : form.hairColor();
    }

    private static Hair ownHair(String style) {
        var hair = CharacterParts.isHair(style) ? mesh(ownMesh(style)) : Hair.NONE;
        return hair.faces().isEmpty() ? mesh(ownMesh(CharacterAppearance.SPIKY_HAIR)) : hair;
    }

    private static Identifier ownMesh(String style) {
        return CharacterParts.id(style).withPath(path -> HAIR_FOLDER + path + MESH);
    }

    /**
     * A form may have a version for each hair style, in a folder named after its mesh. For an addon's style the folder is
     * in the addon that made the style.
     */
    private static Hair transformedHair(Identifier formMesh, String style) {
        String path = formMesh.getPath();
        if (path.endsWith(MESH) && CharacterParts.isHair(style)) {
            var id = CharacterParts.id(style);
            var folder = style.contains(":") ? id : formMesh;
            var forStyle = mesh(folder.withPath(
                    path.substring(0, path.length() - MESH.length()) + "/" + id.getPath() + MESH));
            if (!forStyle.faces().isEmpty()) {
                return forStyle;
            }
        }
        return mesh(formMesh);
    }

    private static Hair mesh(Identifier path) {
        return HAIR_MODELS.computeIfAbsent(path, id -> {
            var faces = loadMesh(id);
            boolean isLong = faces.stream().anyMatch(face -> face.a().y > 0.1F || face.b().y > 0.1F || face.c().y > 0.1F);
            return new Hair(faces, isLong);
        });
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, Vector3f vertex,
                               int color, int light, int overlay) {
        buffer.addVertex(pose, vertex.x, vertex.y, vertex.z).setColor(color).setUv(0.5F, 0.5F)
                .setOverlay(overlay).setLight(light)
                // HairShading does the shading. Pointing every normal up stops entity lighting muddying it.
                .setNormal(pose, 0.0F, -1.0F, 0.0F);
    }

    private static List<Triangle> loadMesh(Identifier path) {
        var resource = Minecraft.getInstance().getResourceManager().getResource(path);
        if (resource.isEmpty()) {
            // Usual for a form without its own version of a hair style.
            return List.of();
        }
        // A face count followed by three XYZ vectors per triangle.
        try (DataInputStream input = new DataInputStream(resource.get().open())) {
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

    record Hair(List<Triangle> faces, boolean isLong) {
        static final Hair NONE = new Hair(List.of(), false);
    }

    record Triangle(Vector3f a, Vector3f b, Vector3f c, Vector3f normal) {}
}
