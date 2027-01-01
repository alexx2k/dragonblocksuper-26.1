package com.alex2k.dragonblocksuper.client.renderer;

import com.alex2k.dragonblocksuper.client.look.PlayerLooks;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import org.joml.Vector3f;

/**
 * Makes room for what is worn. Hair goes inside helmets, and blocks worn as one, and hangs out under them. Anything else
 * on the head, like a scouter, leaves it alone. Long hair lies on a chestplate, not in it.
 *
 * @param width half the room inside the headgear, or 0 without any
 * @param rim   down to here all hair is inside
 * @param free  from here on it hangs as it likes
 * @param shell whether a turtle shell is on the back, for hair to fall over
 */
record HairFit(float width, float rim, float free, boolean chestplate, boolean shell) {
    private static final float PIXEL = 1 / 16.0F;
    private static final float TOP = -8.6F * PIXEL;
    private static final float PLATE = 1.1F * PIXEL;

    static HairFit of(AvatarRenderState state) {
        boolean shell = TurtleShellLayer.isShown(state);
        boolean plate = HumanoidArmorLayer.shouldRender(state.chestEquipment, EquipmentSlot.CHEST);
        if (HumanoidArmorLayer.shouldRender(state.headEquipment, EquipmentSlot.HEAD)) {
            return new HairFit(4.65F * PIXEL, -3 * PIXEL, PIXEL, plate, shell);
        } else if (state.wornHeadType != null || !state.headItem.isEmpty()
                && Boolean.TRUE.equals(state.getRenderData(PlayerLooks.BLOCK_ON_HEAD))) {
            return new HairFit(4.4F * PIXEL, -0.5F * PIXEL, 1.5F * PIXEL, plate, shell);
        }
        return new HairFit(0, 0, 0, plate, shell);
    }

    /** Model height grows downward, with the neck at zero. */
    Vector3f fit(Vector3f point) {
        if (width == 0 && !chestplate && !shell) {
            return point;
        }
        Vector3f at = new Vector3f(point);
        if (width > 0 && at.y < free) {
            float inside = Mth.clamp((free - at.y) / (free - rim), 0, 1);
            // Toward the middle, so that locks keep their order instead of folding over each other.
            float far = Math.max(Math.abs(at.x), Math.abs(at.z));
            float squeeze = Mth.lerp(inside, 1, Math.min(1, width / Math.max(far, 0.001F)));
            at.x *= squeeze;
            at.z *= squeeze;
            at.y = Math.max(at.y, TOP);
        }
        if (chestplate && at.y > 0) {
            at.z += Math.signum(at.z) * PLATE * Mth.clamp(at.y / (2 * PIXEL), 0, 1);
        }
        if (shell && at.y > 0 && at.z > 0) {
            at.z += TurtleShellLayer.height(at.x, at.y);
        }
        return at;
    }
}
