package com.alex2k.dragonblocksuper.client.capsule;

import com.alex2k.dragonblocksuper.item.storage.CapsulePress;
import com.alex2k.dragonblocksuper.item.storage.CapsuleStorageItem;
import com.alex2k.dragonblocksuper.network.CapsulePressPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.Map;

/** Which players are pressing a capsule, and how far through the movement they are. */
public final class CapsulePressAnimation {

    private static final float PRESS = CapsulePress.OPEN_TICKS;
    private static final float HELD_UNTIL = PRESS + 2;
    private static final float END = HELD_UNTIL + 3;

    private static final Map<Integer, Press> ACTIVE = new HashMap<>();

    private record Press(InteractionHand hand, int startTick) {
    }

    /** One moment of the movement, each value from 0 to 1. */
    public record Frame(InteractionHand hand, float raise, float push) {
    }

    private CapsulePressAnimation() {
    }

    public static void start(CapsulePressPayload payload, IPayloadContext context) {
        var entity = context.player().level().getEntity(payload.entityId());
        if (entity != null) {
            ACTIVE.put(payload.entityId(), new Press(
                    payload.offHand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND,
                    entity.tickCount));
        }
    }

    public static void clear() {
        ACTIVE.clear();
    }

    public static float partialTick() {
        return Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
    }

    /** The current frame, or null when this entity is not pressing a capsule. */
    public static Frame frame(LivingEntity entity, float partialTick) {
        Press press = ACTIVE.get(entity.getId());
        if (press == null) {
            return null;
        }

        float age = entity.tickCount - press.startTick() + partialTick;
        if (age < 0 || age >= END
                || !(entity.getItemInHand(press.hand()).getItem() instanceof CapsuleStorageItem)) {
            ACTIVE.remove(entity.getId());
            return null;
        }

        // Both hands come up, the pressing hand stabs down, holds, then everything returns.
        float raise = age < HELD_UNTIL
                ? smooth(age / (PRESS - 3))
                : 1 - smooth((age - HELD_UNTIL) / (END - HELD_UNTIL));
        float push = age < HELD_UNTIL
                ? smooth((age - (PRESS - 3)) / 2)
                : 1 - smooth((age - HELD_UNTIL) / 2);
        return new Frame(press.hand(), raise, push);
    }

    private static float smooth(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
