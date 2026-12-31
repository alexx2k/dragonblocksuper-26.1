package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.dodge.Dodge;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A request to dodge. It carries nothing: the server already knows the held keys and checks everything else. */
public record DodgePayload() implements CustomPacketPayload {
    public static final Type<DodgePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "dodge"));

    public static final StreamCodec<ByteBuf, DodgePayload> STREAM_CODEC = StreamCodec.unit(new DodgePayload());

    @Override
    public Type<DodgePayload> type() {
        return TYPE;
    }

    public static void handle(DodgePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Dodge.request(player);
        }
    }
}
