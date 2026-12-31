package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.move.MoveEditing;
import com.alex2k.dragonblocksuper.move.PlayerMove.Upgrade;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * A request about the player's own moves. The server checks everything.
 *
 * @param key   which move. Unused by {@link Action#SELECT}
 * @param value the slot, or the {@link Upgrade}
 */
public record MoveActionPayload(Action action, int key, int value) implements CustomPacketPayload {
    public enum Action {
        SELECT, EQUIP, UPGRADE, DELETE;

        static final StreamCodec<ByteBuf, Action> STREAM_CODEC =
                ByteBufCodecs.idMapper(index -> values()[Math.clamp(index, 0, values().length - 1)], Action::ordinal);
    }

    public static final Type<MoveActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "move_action"));

    public static final StreamCodec<ByteBuf, MoveActionPayload> STREAM_CODEC = StreamCodec.composite(
            Action.STREAM_CODEC, MoveActionPayload::action,
            ByteBufCodecs.VAR_INT, MoveActionPayload::key,
            ByteBufCodecs.VAR_INT, MoveActionPayload::value,
            MoveActionPayload::new);

    @Override
    public Type<MoveActionPayload> type() {
        return TYPE;
    }

    public static void handle(MoveActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        switch (payload.action()) {
            case SELECT -> MoveEditing.select(player, payload.value());
            case EQUIP -> MoveEditing.equip(player, payload.key(), payload.value());
            case UPGRADE -> {
                if (payload.value() >= 0 && payload.value() < Upgrade.values().length) {
                    MoveEditing.upgrade(player, payload.key(), Upgrade.values()[payload.value()]);
                }
            }
            case DELETE -> MoveEditing.delete(player, payload.key());
        }
    }
}
