package com.alex2k.dragonblocksuper.client.character;

import com.alex2k.dragonblocksuper.client.story.ClientStory;
import com.alex2k.dragonblocksuper.client.story.StandView;
import com.alex2k.dragonblocksuper.entity.character.AnimatedCharacter;
import com.alex2k.dragonblocksuper.entity.character.CharacterEntity;
import com.alex2k.dragonblocksuper.entity.character.CharacterKind;
import com.alex2k.dragonblocksuper.entity.character.CharacterMotion;
import com.alex2k.dragonblocksuper.story.Cast;
import com.alex2k.dragonblocksuper.story.entity.StoryNpc;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Draws every character model. The pose comes from {@link CharacterAnimator}. */
public class CharacterRenderer<T extends Mob & AnimatedCharacter>
        extends EntityRenderer<T, CharacterRenderer.State> {
    /** Roshi swaps bodies here, while his "power_up" clip bursts open. */
    private static final float GROWN_TICK = 33;
    private static final float GROW_TICKS = 60;
    private static final float SHRINK_TICKS = 44;
    private static final float SHRINK_SWAP_TICK = 12;
    /** Stretching any further would show seams, so the flash covers the rest. */
    private static final float MOST_GROWTH = 0.85F;
    private static final String GROW_CLIP = "power_up";

    public static class State extends LivingEntityRenderState {
        CharacterModel model;
        Matrix4f[] pose;
        String hiddenPart;
        float stretchWide = 1;
        float stretchTall = 1;
        /** How white it glows, 0 to 1. */
        public float flash;
        float width;
    }

    private final List<CharacterModel> models;

    public CharacterRenderer(EntityRendererProvider.Context context, CharacterKind kind) {
        super(context);
        models = kind.forms().stream().map(form -> CharacterModel.load(form.name())).toList();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(T entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.bodyRot = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        float headRot = Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot);
        state.yRot = Mth.wrapDegrees(headRot - state.bodyRot);
        state.xRot = entity.getXRot(partialTick);
        state.scale = entity.getScale();
        state.hasRedOverlay = entity.hurtTime > 0 || entity.deathTime > 0;
        state.deathTime = entity.deathTime > 0 ? entity.deathTime + partialTick : 0;
        state.flash = 0;
        state.stretchWide = 1;
        state.stretchTall = 1;
        state.width = entity.getBbWidth();
        state.hiddenPart = entity.isArmed() ? null : "sword";

        CharacterMotion motion = entity.motion();
        var in = new CharacterAnimator.Input();
        // So that a crowd does not breathe in step.
        in.age = state.ageInTicks + (entity.getId() & 63) * 5;
        in.walkPosition = entity.walkAnimation.position(partialTick);
        in.walkSpeed = entity.walkAnimation.speed(partialTick);
        in.headYaw = state.yRot;
        in.headPitch = state.xRot;
        in.turning = motion.turning(partialTick);
        in.air = motion.air(partialTick);
        in.sitting = entity.isPassenger();
        in.hurt = entity.hurtTime > 0 ? Math.max(0, (entity.hurtTime - partialTick) / entity.hurtDuration) : 0;

        state.model = models.get(motion.form());
        if (StandView.hidesName(entity)) {
            state.nameTag = null;
        }
        changeForm(state, in, motion, partialTick);
        // Two people at one place can be at different points of the story.
        if (entity instanceof StoryNpc npc) {
            if (ClientStory.isHidden(npc)) {
                state.isInvisible = true;
                state.nameTag = null;
            } else if (npc.livesAt() != null) {
                Cast.look(npc.livesAt(), npc.npcId(), ClientStory.progress(), ClientStory::quest)
                        .ifPresent(look -> state.model = models.get(npc.kind().find(look)));
            }
            if (!(npc.livesAt() == null ? npc.wearsShell() : Cast.wearsShell(ClientStory.progress(), ClientStory::quest))
                    && (npc.kind() == CharacterKind.CHILD_GOKU || npc.kind() == CharacterKind.KID_KRILLIN)) {
                state.hiddenPart = "shell";
            }
        }
        if (state.model == null) {
            return;
        }
        if (in.playing == null) {
            in.playing = playing(state.model, motion.playing(partialTick));
        }
        in.fading = playing(state.model, motion.fading(partialTick));
        state.pose = CharacterAnimator.pose(state.model.mesh(), in).matrices();
    }

    private static CharacterAnimator.Playing playing(CharacterModel model, CharacterMotion.Playing playing) {
        var clip = playing == null ? null : model.clips().get(playing.action());
        return clip == null ? null : new CharacterAnimator.Playing(clip, playing.tick(), playing.strength());
    }

    private void changeForm(State state, CharacterAnimator.Input in, CharacterMotion motion, float partialTick) {
        float tick = motion.formTicks(partialTick);
        CharacterModel before = models.get(motion.formerForm());
        CharacterModel after = state.model;
        if (tick < 0 || tick >= GROW_TICKS || before == after || before == null || after == null) {
            return;
        }
        if (after.clips().containsKey(GROW_CLIP)) {
            boolean growing = motion.form() > motion.formerForm();
            float swap = growing ? GROWN_TICK : SHRINK_SWAP_TICK;
            state.model = tick < swap ? before : after;
            if (growing) {
                in.playing = new CharacterAnimator.Playing(state.model.clips().get(GROW_CLIP), tick, 1);
                in.growInto = after.mesh();
                in.growth = tick < swap ? MOST_GROWTH * ease((tick - 6) / (swap - 6)) : 0;
            } else {
                in.growInto = before.mesh();
                in.growth = tick < swap ? 0 : MOST_GROWTH * (1 - ease((tick - swap) / (SHRINK_TICKS - swap)));
            }
            state.flash = Math.max(0, 1 - Math.abs(tick - swap) / 7);
        } else if (tick < CharacterEntity.PUFF_TICK * 2) {
            // Squashed toward the other size, swapped in a puff of smoke, then back into shape.
            float swap = CharacterEntity.PUFF_TICK;
            boolean first = tick < swap;
            state.model = first ? before : after;
            float middle = Mth.sqrt(before.mesh().height * after.mesh().height);
            float amount = 1 - Math.abs(tick - swap) / swap;
            float size = Mth.lerp(ease(amount), 1, middle / state.model.mesh().height);
            state.stretchTall = size * (1 - 0.15F * amount);
            state.stretchWide = size * (1 + 0.12F * amount);
            state.flash = amount * amount;
        }
    }

    private static float ease(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        return x * x * (3 - 2 * x);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, poseStack, collector, camera);
        if (state.model == null || state.isInvisible && !state.appearsGlowing()) {
            return;
        }
        poseStack.pushPose();
        // The model's face points along positive Z.
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.bodyRot));
        poseStack.scale(state.scale * state.stretchWide, state.scale * state.stretchTall,
                state.scale * state.stretchWide);
        if (state.deathTime > 0) {
            float fall = Mth.sqrt((state.deathTime - 1) / 20.0F * 1.6F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(90.0F * Math.min(fall, 1.0F)));
        }
        int overlay = LivingEntityRenderer.getOverlayCoords(state, state.flash);
        int light = state.lightCoords;
        var mesh = state.model.mesh();
        // These belong to this frame: the state is reused, and drawing happens later.
        var pose = state.pose;
        String hidden = state.hiddenPart;
        if (!state.isInvisible) {
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(state.model.texture()),
                    (at, buffer) -> draw(mesh, pose, hidden, at, buffer, 0xFFFFFFFF, light, overlay));
        }
        if (state.appearsGlowing()) {
            int outline = state.outlineColor;
            collector.submitCustomGeometry(poseStack, RenderTypes.outline(state.model.texture()),
                    (at, buffer) -> draw(mesh, pose, hidden, at, buffer, outline, light, OverlayTexture.NO_OVERLAY));
        }
        poseStack.popPose();
    }

    private static void draw(CharacterMesh mesh, Matrix4f[] pose, String hidden, PoseStack.Pose at,
                             VertexConsumer buffer, int color, int light, int overlay) {
        var corner = new Vector3f();
        var normal = new Vector3f();
        var place = new Matrix4f();
        var turn = new Matrix3f();
        for (int i = 0; i < pose.length; i++) {
            var part = mesh.parts[i];
            if (part.name().equals(hidden)) {
                continue;
            }
            at.pose().mul(pose[i], place);
            place.normal(turn);
            float[] corners = part.corners();
            for (int quad = 0; quad < part.glow().length; quad++) {
                normal.set(part.normals()[quad * 3], part.normals()[quad * 3 + 1], part.normals()[quad * 3 + 2])
                        .mul(turn).normalize();
                int shine = part.glow()[quad] ? LightCoordsUtil.FULL_BRIGHT : light;
                for (int c = 0; c < CharacterMesh.FLOATS_PER_QUAD; c += 5) {
                    int k = quad * CharacterMesh.FLOATS_PER_QUAD + c;
                    place.transformPosition(corners[k], corners[k + 1], corners[k + 2], corner);
                    buffer.addVertex(corner.x, corner.y, corner.z, color, corners[k + 3], corners[k + 4], overlay,
                            shine, normal.x, normal.y, normal.z);
                }
            }
        }
    }

    @Override
    protected float getShadowRadius(State state) {
        return Math.min(state.width * 0.6F, 2.5F) * state.scale;
    }

    /** The bodies reach past their hitboxes: Shenron's coils, the Great Ape's tail, a raised sword. */
    @Override
    protected AABB getBoundingBoxForCulling(T entity) {
        CharacterModel model = models.get(entity.motion().form());
        return model == null ? super.getBoundingBoxForCulling(entity)
                : entity.getBoundingBox().inflate(model.mesh().reach * entity.getScale());
    }
}
