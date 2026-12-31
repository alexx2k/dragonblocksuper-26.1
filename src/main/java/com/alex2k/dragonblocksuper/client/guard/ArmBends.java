package com.alex2k.dragonblocksuper.client.guard;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;

/**
 * Asks for arms that fold at the elbow. The pose that sets this also turns the shoulders and hides vanilla's own arms.
 *
 * @param right in radians, up to 0, or NaN to leave that arm to vanilla
 */
public record ArmBends(float right, float left) {
    public static final ContextKey<ArmBends> KEY =
            new ContextKey<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "arm_bends"));
}
