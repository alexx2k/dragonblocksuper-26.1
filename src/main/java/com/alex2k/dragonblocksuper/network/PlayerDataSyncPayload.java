package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record PlayerDataSyncPayload(
        int strength,
        int vitality,
        int spirit,
        int agility,
        int control,
        int willpower,
        int strengthXp,
        int vitalityXp,
        int spiritXp,
        int agilityXp,
        int controlXp,
        int willpowerXp,
        int currentKi,
        int maxKi
) implements CustomPacketPayload {

    public static final Type<PlayerDataSyncPayload> TYPE =
            new Type<>(
                    Identifier.fromNamespaceAndPath(
                            DragonBlockSuper.MODID,
                            "player_data_sync"
                    )
            );

    public static final StreamCodec<ByteBuf, PlayerDataSyncPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buffer, payload) -> {
                        ByteBufCodecs.VAR_INT.encode(buffer, payload.strength());
                        ByteBufCodecs.VAR_INT.encode(buffer, payload.vitality());
                        ByteBufCodecs.VAR_INT.encode(buffer, payload.spirit());
                        ByteBufCodecs.VAR_INT.encode(buffer, payload.agility());
                        ByteBufCodecs.VAR_INT.encode(buffer, payload.control());
                        ByteBufCodecs.VAR_INT.encode(buffer, payload.willpower());

                        ByteBufCodecs.VAR_INT.encode(buffer, payload.strengthXp());
                        ByteBufCodecs.VAR_INT.encode(buffer, payload.vitalityXp());
                        ByteBufCodecs.VAR_INT.encode(buffer, payload.spiritXp());
                        ByteBufCodecs.VAR_INT.encode(buffer, payload.agilityXp());
                        ByteBufCodecs.VAR_INT.encode(buffer, payload.controlXp());
                        ByteBufCodecs.VAR_INT.encode(buffer, payload.willpowerXp());

                        ByteBufCodecs.VAR_INT.encode(buffer, payload.currentKi());
                        ByteBufCodecs.VAR_INT.encode(buffer, payload.maxKi());
                    },
                    buffer -> new PlayerDataSyncPayload(
                            ByteBufCodecs.VAR_INT.decode(buffer),
                            ByteBufCodecs.VAR_INT.decode(buffer),
                            ByteBufCodecs.VAR_INT.decode(buffer),
                            ByteBufCodecs.VAR_INT.decode(buffer),
                            ByteBufCodecs.VAR_INT.decode(buffer),
                            ByteBufCodecs.VAR_INT.decode(buffer),

                            ByteBufCodecs.VAR_INT.decode(buffer),
                            ByteBufCodecs.VAR_INT.decode(buffer),
                            ByteBufCodecs.VAR_INT.decode(buffer),
                            ByteBufCodecs.VAR_INT.decode(buffer),
                            ByteBufCodecs.VAR_INT.decode(buffer),
                            ByteBufCodecs.VAR_INT.decode(buffer),

                            ByteBufCodecs.VAR_INT.decode(buffer),
                            ByteBufCodecs.VAR_INT.decode(buffer)
                    )
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}