package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Shenron asks for a wish, or is done waiting for one. */
public record WishPayload(boolean open) implements CustomPacketPayload {
    public static final WishPayload OPEN = new WishPayload(true);
    public static final WishPayload CLOSE = new WishPayload(false);
    public static final Type<WishPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "wish"));
    public static final StreamCodec<ByteBuf, WishPayload> STREAM_CODEC =
            ByteBufCodecs.BOOL.map(WishPayload::new, WishPayload::open);

    @Override
    public Type<WishPayload> type() {
        return TYPE;
    }
}
