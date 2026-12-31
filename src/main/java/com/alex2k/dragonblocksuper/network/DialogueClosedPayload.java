package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.story.Story;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The player read or skipped a dialogue. The server checks what that means. */
public record DialogueClosedPayload(int dialogue) implements CustomPacketPayload {
    public static final Type<DialogueClosedPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "dialogue_closed"));

    public static final StreamCodec<ByteBuf, DialogueClosedPayload> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(DialogueClosedPayload::new, DialogueClosedPayload::dialogue);

    @Override
    public Type<DialogueClosedPayload> type() {
        return TYPE;
    }

    public static void handle(DialogueClosedPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Story.closeDialogue(player, payload.dialogue());
        }
    }
}
