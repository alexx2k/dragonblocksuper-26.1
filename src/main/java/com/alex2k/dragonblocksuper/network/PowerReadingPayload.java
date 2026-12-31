package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** What the scouter reads. Answers {@link ScanPayload}. */
public record PowerReadingPayload(int entity, int power) implements CustomPacketPayload {
    public static final Type<PowerReadingPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "power_reading"));

    public static final StreamCodec<ByteBuf, PowerReadingPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PowerReadingPayload::entity,
            ByteBufCodecs.VAR_INT, PowerReadingPayload::power,
            PowerReadingPayload::new);

    @Override
    public Type<PowerReadingPayload> type() {
        return TYPE;
    }
}
