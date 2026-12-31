package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A request to learn a taught move or skill. The server checks everything. */
public record LearnAbilityPayload(Identifier ability) implements CustomPacketPayload {
    public static final Type<LearnAbilityPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "learn_ability"));

    public static final StreamCodec<ByteBuf, LearnAbilityPayload> STREAM_CODEC =
            Identifier.STREAM_CODEC.map(LearnAbilityPayload::new, LearnAbilityPayload::ability);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(LearnAbilityPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Abilities.find(payload.ability()).ifPresent(ability -> Abilities.learn(player, ability));
        }
    }
}
