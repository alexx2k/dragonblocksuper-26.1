package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.move.MoveCasting;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The fire key went down or up. The server knows which move is selected and times the charge itself. */
public record FireMovePayload(boolean pressed) implements CustomPacketPayload {
    public static final Type<FireMovePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "fire_move"));

    public static final StreamCodec<ByteBuf, FireMovePayload> STREAM_CODEC =
            ByteBufCodecs.BOOL.map(FireMovePayload::new, FireMovePayload::pressed);

    @Override
    public Type<FireMovePayload> type() {
        return TYPE;
    }

    public static void handle(FireMovePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            if (payload.pressed()) {
                MoveCasting.press(player);
            } else {
                MoveCasting.release(player);
            }
        }
    }
}
