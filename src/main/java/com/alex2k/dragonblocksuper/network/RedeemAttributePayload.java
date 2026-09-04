package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.progression.AttributeType;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record RedeemAttributePayload(
        AttributeType attribute
) implements CustomPacketPayload {

    public static final Type<RedeemAttributePayload> TYPE =
            new Type<>(
                    Identifier.fromNamespaceAndPath(
                            DragonBlockSuper.MODID,
                            "redeem_attribute"
                    )
            );

    public static final StreamCodec<ByteBuf, RedeemAttributePayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    payload -> payload.attribute().ordinal(),
                    ordinal -> new RedeemAttributePayload(
                            AttributeType.values()[ordinal]
                    )
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}