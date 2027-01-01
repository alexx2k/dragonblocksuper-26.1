package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.ability.Abilities;
import com.alex2k.dragonblocksuper.player.ability.SkillLevels;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A request to bring a learned skill to its next level. The server checks everything. */
public record RaiseSkillPayload(Identifier skill, int level) implements CustomPacketPayload {
    public static final Type<RaiseSkillPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "raise_skill"));
    public static final StreamCodec<ByteBuf, RaiseSkillPayload> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, RaiseSkillPayload::skill,
            ByteBufCodecs.VAR_INT, RaiseSkillPayload::level,
            RaiseSkillPayload::new);

    @Override
    public Type<RaiseSkillPayload> type() {
        return TYPE;
    }

    public static void handle(RaiseSkillPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            Abilities.find(payload.skill()).ifPresent(skill -> SkillLevels.raise(player, skill, payload.level()));
        }
    }
}
