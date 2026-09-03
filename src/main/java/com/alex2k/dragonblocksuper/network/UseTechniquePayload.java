package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record UseTechniquePayload(int slot) implements CustomPacketPayload {

    public static final Type<UseTechniquePayload> TYPE =
            new Type<>(
                    Identifier.fromNamespaceAndPath(
                            DragonBlockSuper.MODID,
                            "use_technique"
                    )
            );

    public static final StreamCodec<ByteBuf, UseTechniquePayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    UseTechniquePayload::slot,
                    UseTechniquePayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}