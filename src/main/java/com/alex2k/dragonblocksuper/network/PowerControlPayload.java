package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.data.ModAttachments;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.player.form.Transformations;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatCalculator;
import com.alex2k.dragonblocksuper.player.stat.PlayerStatModifiers;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PowerControlPayload(Action action) implements CustomPacketPayload {
    public enum Action { RAISE, LOWER, DESCEND }

    public static final Type<PowerControlPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "power_control"));
    public static final StreamCodec<ByteBuf, PowerControlPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(index -> Action.values()[index], Action::ordinal),
            PowerControlPayload::action, PowerControlPayload::new);

    @Override
    public Type<PowerControlPayload> type() {
        return TYPE;
    }

    public static void handle(PowerControlPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !player.isAlive()
                || player.isSpectator() || !player.getData(ModAttachments.CHARACTER_APPEARANCE).created()) {
            return;
        }

        if (payload.action() == Action.DESCEND) {
            // Only leaves the form. Power release stays where it was.
            Transformations.descend(player);
            return;
        }
        var state = PlayerStateHelper.get(player);
        int current = state.releasePercent();
        int cap = PlayerStatCalculator.getMaxReleasePercent(PlayerDataHelper.get(player).getAttributes().getControl());
        int minimum = PlayerStatCalculator.MIN_RELEASE_PERCENT;
        int step = PlayerStatCalculator.RELEASE_STEP;
        int next = switch (payload.action()) {
            case RAISE -> Math.min(cap, current + step);
            case LOWER -> Math.max(minimum, current - step);
            case DESCEND -> current;
        };
        if (next != current && !state.tryAdjustRelease(player.level().getGameTime())) {
            return;
        }
        state.chooseRelease(next, cap);
        if (next != current) {
            PlayerStatModifiers.applyStrength(player);
            PlayerDataSync.sync(player);
        }
    }
}
