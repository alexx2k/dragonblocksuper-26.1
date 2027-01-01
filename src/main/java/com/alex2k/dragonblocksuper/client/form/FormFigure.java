package com.alex2k.dragonblocksuper.client.form;

import com.alex2k.dragonblocksuper.client.pole.PoleArms;
import com.alex2k.dragonblocksuper.client.flight.FlightClientEvents;
import com.alex2k.dragonblocksuper.client.guard.GuardPose;
import com.alex2k.dragonblocksuper.client.ki.CastPose;
import com.alex2k.dragonblocksuper.client.look.PlayerLooks;
import com.alex2k.dragonblocksuper.player.data.CharacterAppearance;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.form.PlayerForm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The player standing still in one of their forms, for menus. */
public final class FormFigure {
    /** Height to leave for the tallest hair, in blocks. */
    public static final float HEIGHT = 2.5F;

    private FormFigure() {
    }

    /**
     * @param form null for the base form
     * @param turn degrees away from facing the viewer
     */
    public static void draw(GuiGraphicsExtractor g, LocalPlayer player, PlayerForm form, float turn, float scale,
                            int x0, int y0, int x1, int y1) {
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(player, 1.0F)
                instanceof AvatarRenderState state)) {
            return;
        }
        // Whatever the player is doing right now, the figure only stands there.
        state.shadowPieces.clear();
        state.outlineColor = 0;
        state.nameTag = null;
        state.pose = Pose.STANDING;
        state.bodyRot = 180;
        state.yRot = 0;
        state.xRot = 0;
        state.scale = 1;
        state.walkAnimationSpeed = 0;
        state.swimAmount = 0;
        state.attackTime = 0;
        state.deathTime = 0;
        state.capeLean = 0;
        state.isCrouching = false;
        state.isPassenger = false;
        state.isFallFlying = false;
        state.isVisuallySwimming = false;
        state.hasRedOverlay = false;
        state.setRenderData(GuardPose.RAISE, null);
        state.setRenderData(CastPose.FRAME, null);
        PoleArms.drop(state);
        FlightClientEvents.land(state);
        state.rightHandItemState.clear();
        state.leftHandItemState.clear();
        // Hair tells the forms apart, so nothing may cover it.
        state.headItem.clear();
        state.headEquipment = ItemStack.EMPTY;
        state.skin = player.getSkin();
        PlayerLooks.show(state, new PlayerLooks.Shown(
                player.getExistingData(ModAttachments.CHARACTER_APPEARANCE).orElse(CharacterAppearance.DEFAULT), form));
        var rotation = new Quaternionf().rotateZ((float) Math.PI).rotateX((float) Math.toRadians(-6))
                .rotateY((float) Math.toRadians(turn));
        // The feet stand near the lower edge of the box.
        float down = (y1 - y0) / 2.0F / scale - 0.12F;
        g.entity(state, scale, new Vector3f(0, down, 0), rotation, null, x0, y0, x1, y1);
    }
}
