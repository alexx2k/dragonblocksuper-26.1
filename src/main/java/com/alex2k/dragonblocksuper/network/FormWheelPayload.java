package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.form.PlayerForms;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What the player wants on their transformation wheel, in order. The server checks everything. */
public record FormWheelPayload(List<Identifier> forms) implements CustomPacketPayload {
    public static final Type<FormWheelPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "form_wheel"));
    public static final StreamCodec<ByteBuf, FormWheelPayload> STREAM_CODEC = Identifier.STREAM_CODEC
            .apply(ByteBufCodecs.list(PlayerForms.WHEEL_SIZE)).map(FormWheelPayload::new, FormWheelPayload::forms);

    @Override
    public Type<FormWheelPayload> type() {
        return TYPE;
    }

    public static void handle(FormWheelPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            PlayerForms.setWheel(player, payload.forms());
        }
    }
}
