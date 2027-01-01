package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.move.MoveEditing;
import com.alex2k.dragonblocksuper.move.MoveTrim;
import com.alex2k.dragonblocksuper.move.PlayerMove;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Creates a move, or changes the name and colours of one. The server checks everything.
 *
 * @param key  which move to change, or {@link #NEW}
 * @param kind what a new move is a version of. Ignored otherwise
 */
public record SaveMovePayload(int key, Identifier kind, String name, int color, int core, MoveTrim trim)
        implements CustomPacketPayload {
    public static final int NEW = -1;

    public static final Type<SaveMovePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "save_move"));

    public static final StreamCodec<ByteBuf, SaveMovePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, SaveMovePayload::key,
            Identifier.STREAM_CODEC, SaveMovePayload::kind,
            ByteBufCodecs.stringUtf8(PlayerMove.MAX_NAME), SaveMovePayload::name,
            ByteBufCodecs.INT, SaveMovePayload::color,
            ByteBufCodecs.INT, SaveMovePayload::core,
            MoveTrim.STREAM_CODEC, SaveMovePayload::trim,
            SaveMovePayload::new);

    @Override
    public Type<SaveMovePayload> type() {
        return TYPE;
    }

    public static void handle(SaveMovePayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        if (payload.key() == NEW) {
            MoveEditing.create(player, payload.kind(), payload.name(), payload.color(), payload.core(),
                    payload.trim());
        } else {
            MoveEditing.restyle(player, payload.key(), payload.name(), payload.color(), payload.core(),
                    payload.trim());
        }
    }
}
