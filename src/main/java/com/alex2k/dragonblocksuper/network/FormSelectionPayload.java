package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.form.Transformations;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record FormSelectionPayload(Identifier formId) implements CustomPacketPayload {
    public static final Type<FormSelectionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "select_form"));
    public static final StreamCodec<ByteBuf, FormSelectionPayload> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, FormSelectionPayload::formId, FormSelectionPayload::new);

    @Override
    public Type<FormSelectionPayload> type() {
        return TYPE;
    }

    public static void handle(FormSelectionPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Transformations.selectForm(player, payload.formId());
        }
    }
}
