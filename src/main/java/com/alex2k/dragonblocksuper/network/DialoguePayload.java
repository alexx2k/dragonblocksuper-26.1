package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Shows dialogue. The client answers with {@link DialogueClosedPayload} once it is read or skipped. */
public record DialoguePayload(int dialogue, List<Line> lines) implements CustomPacketPayload {
    public static final Type<DialoguePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "dialogue"));

    public static final StreamCodec<ByteBuf, DialoguePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DialoguePayload::dialogue,
            Line.STREAM_CODEC.apply(ByteBufCodecs.list()), DialoguePayload::lines,
            DialoguePayload::new);

    /** Translation keys, so everyone reads it in their own language. */
    public record Line(String speaker, String text) {
        static final StreamCodec<ByteBuf, Line> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Line::speaker,
                ByteBufCodecs.STRING_UTF8, Line::text,
                Line::new);
    }

    @Override
    public Type<DialoguePayload> type() {
        return TYPE;
    }
}
