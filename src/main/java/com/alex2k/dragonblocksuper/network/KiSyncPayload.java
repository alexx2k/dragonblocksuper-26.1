package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record KiSyncPayload(
        int currentKi,
        int maxKi
) implements CustomPacketPayload {

    public static final Type<KiSyncPayload> TYPE =
            new Type<>(
                    Identifier.fromNamespaceAndPath(
                            DragonBlockSuper.MODID,
                            "ki_sync"
                    )
            );

    public static final StreamCodec<ByteBuf, KiSyncPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    KiSyncPayload::currentKi,

                    ByteBufCodecs.VAR_INT,
                    KiSyncPayload::maxKi,

                    KiSyncPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}