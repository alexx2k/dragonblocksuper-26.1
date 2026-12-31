package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Tells a player and everyone watching them to animate a capsule press. */
public record CapsulePressPayload(int entityId, boolean offHand) implements CustomPacketPayload {

    public static final Type<CapsulePressPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "capsule_press"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CapsulePressPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, CapsulePressPayload::entityId,
                    ByteBufCodecs.BOOL, CapsulePressPayload::offHand,
                    CapsulePressPayload::new);

    @Override
    public Type<CapsulePressPayload> type() {
        return TYPE;
    }
}
