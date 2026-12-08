package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.form.Transformations;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SuperSaiyanPayload(boolean pressed) implements CustomPacketPayload {
    public static final Type<SuperSaiyanPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "super_saiyan"));
    public static final StreamCodec<ByteBuf, SuperSaiyanPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.BOOL, SuperSaiyanPayload::pressed, SuperSaiyanPayload::new);

    @Override
    public Type<SuperSaiyanPayload> type() {
        return TYPE;
    }

    public static void handle(SuperSaiyanPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Transformations.handleShortcut(player, payload.pressed());
        }
    }
}
