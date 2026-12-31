package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Tells a player their dodge was accepted: the level direction to move, and when they can dodge again. */
public record DodgeStartPayload(float x, float z, int cooldownTicks) implements CustomPacketPayload {
    public static final Type<DodgeStartPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "dodge_start"));

    public static final StreamCodec<ByteBuf, DodgeStartPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, DodgeStartPayload::x,
            ByteBufCodecs.FLOAT, DodgeStartPayload::z,
            ByteBufCodecs.VAR_INT, DodgeStartPayload::cooldownTicks,
            DodgeStartPayload::new);

    @Override
    public Type<DodgeStartPayload> type() {
        return TYPE;
    }
}
