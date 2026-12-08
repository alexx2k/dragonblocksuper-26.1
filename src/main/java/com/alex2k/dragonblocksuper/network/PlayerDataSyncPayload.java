package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.data.Race;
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
        int trainingPoints,
        Race race,
        int currentKi,
        int maxKi,
        int releasePercent,
        int maxReleasePercent
) implements CustomPacketPayload {

    public static final Type<PlayerDataSyncPayload> TYPE =
            new Type<>(
                    Identifier.fromNamespaceAndPath(
                            DragonBlockSuper.MODID,
                            "player_data_sync"
                    )
            );

    private static final StreamCodec<ByteBuf, Race> RACE_CODEC =
            ByteBufCodecs.fromCodec(Race.CODEC);

    public static final StreamCodec<ByteBuf, PlayerDataSyncPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buffer, payload) -> {
                        ByteBufCodecs.VAR_INT.encode(buffer, payload.strength());
                        ByteBufCodecs.VAR_INT.encode(buffer, payload.vitality());
                        ByteBufCodecs.VAR_INT.encode(buffer, payload.spirit());
                        ByteBufCodecs.VAR_INT.encode(buffer, payload.agility());
                        ByteBufCodecs.VAR_INT.encode(buffer, payload.control());
                        ByteBufCodecs.VAR_INT.encode(buffer, payload.willpower());

                        ByteBufCodecs.VAR_INT.encode(buffer, payload.trainingPoints());
                        RACE_CODEC.encode(buffer, payload.race());

                        ByteBufCodecs.VAR_INT.encode(buffer, payload.currentKi());
                        ByteBufCodecs.VAR_INT.encode(buffer, payload.maxKi());
                        ByteBufCodecs.VAR_INT.encode(buffer, payload.releasePercent());
                        ByteBufCodecs.VAR_INT.encode(buffer, payload.maxReleasePercent());
                    },
                    buffer -> new PlayerDataSyncPayload(
                            ByteBufCodecs.VAR_INT.decode(buffer),
                            ByteBufCodecs.VAR_INT.decode(buffer),
                            ByteBufCodecs.VAR_INT.decode(buffer),
                            ByteBufCodecs.VAR_INT.decode(buffer),
                            ByteBufCodecs.VAR_INT.decode(buffer),
                            ByteBufCodecs.VAR_INT.decode(buffer),

                            ByteBufCodecs.VAR_INT.decode(buffer),
                            RACE_CODEC.decode(buffer),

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