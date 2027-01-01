package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.sense.KiSense;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Starts or stops sensing Ki. */
public record SensePayload(boolean on) implements CustomPacketPayload {
    public static final Type<SensePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "sense"));
    public static final StreamCodec<ByteBuf, SensePayload> STREAM_CODEC =
            ByteBufCodecs.BOOL.map(SensePayload::new, SensePayload::on);

    @Override
    public Type<SensePayload> type() {
        return TYPE;
    }

    public static void handle(SensePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            KiSense.set(player, payload.on());
        }
    }
}
