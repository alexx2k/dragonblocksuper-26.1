package com.alex2k.dragonblocksuper.client.character;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.entity.DragonBallEntity;
import com.alex2k.dragonblocksuper.player.data.Journey;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** A Dragon Ball: always lit from within, pulsing slowly like the balls do when others are near. */
public final class DragonBallRenderer extends EntityRenderer<DragonBallEntity, DragonBallRenderer.State> {
    public static final class State extends EntityRenderState {
        int stars;
        float turn;
        boolean found;
    }

    private final CharacterMesh mesh;

    public DragonBallRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.2F;
        try (var stream = Minecraft.getInstance().getResourceManager().open(
                Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "models/entity/character/dragon_ball.mesh"))) {
            mesh = CharacterMesh.read(stream);
        } catch (IOException exception) {
            throw new IllegalStateException("Couldn't read the Dragon Ball model", exception);
        }
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(DragonBallEntity entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.stars = Mth.clamp(entity.stars(), 1, Journey.BALLS);
        state.turn = entity.getYRot();
        var player = Minecraft.getInstance().player;
        // One that a friend is still looking for is a pale shape to whoever has it already.
        state.found = player != null && Journey.of(player).hasBall(state.stars) && !Journey.of(player).hasAllBalls();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, poseStack, collector, camera);
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.turn));
        float pulse = 0.5F + 0.5F * Mth.sin(state.ageInTicks * 0.12F);
        int bright = state.found ? state.lightCoords : LightCoordsUtil.FULL_BRIGHT;
        int overlay = OverlayTexture.pack(OverlayTexture.u(state.found ? 0 : pulse * 0.25F), OverlayTexture.v(false));
        int color = state.found ? 0x70FFFFFF : 0xFFFFFFFF;
        var texture = Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "textures/entity/dragon_ball/" + state.stars + ".png");
        collector.submitCustomGeometry(poseStack, state.found ? RenderTypes.entityTranslucent(texture) : RenderTypes.entityCutout(texture),
                (at, buffer) -> {
            var corner = new Vector3f();
            var normal = new Vector3f();
            for (var part : mesh.parts) {
                float[] corners = part.corners();
                for (int c = 0; c < corners.length; c += 5) {
                    int quad = c / CharacterMesh.FLOATS_PER_QUAD;
                    at.pose().transformPosition(corners[c], corners[c + 1], corners[c + 2], corner);
                    normal.set(part.normals()[quad * 3], part.normals()[quad * 3 + 1], part.normals()[quad * 3 + 2])
                            .mul(at.normal());
                    buffer.addVertex(corner.x, corner.y, corner.z, color, corners[c + 3], corners[c + 4], overlay, bright,
                            normal.x, normal.y, normal.z);
                }
            }
        });
        poseStack.popPose();
    }
}
