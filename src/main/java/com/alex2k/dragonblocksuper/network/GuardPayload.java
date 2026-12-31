package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.guard.Guard;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The block key was pressed or released. The server decides whether the guard goes up. */
public record GuardPayload(boolean held) implements CustomPacketPayload {
    public static final Type<GuardPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "guard"));

    public static final StreamCodec<ByteBuf, GuardPayload> STREAM_CODEC =
            ByteBufCodecs.BOOL.map(GuardPayload::new, GuardPayload::held);

    @Override
    public Type<GuardPayload> type() {
        return TYPE;
    }

    public static void handle(GuardPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Guard.setHeld(player, payload.held());
        }
    }
}
