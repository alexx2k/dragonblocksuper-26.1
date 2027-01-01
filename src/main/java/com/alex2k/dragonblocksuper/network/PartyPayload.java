package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * What a player sees of their party.
 *
 * @param members    everyone in it, the leader first and the player themselves included. Empty without a party
 * @param invitedBy  who waits for an answer to an invitation
 * @param challenger who waits for an answer to a duel
 * @param dueling    the opponent in a duel under way
 */
public record PartyPayload(List<Member> members, Optional<String> invitedBy, Optional<String> challenger,
                           Optional<UUID> dueling) implements CustomPacketPayload {
    public static final PartyPayload NONE = new PartyPayload(List.of(), Optional.empty(), Optional.empty(), Optional.empty());

    /**
     * @param health in percent, or -1 while they are away
     * @param balls  Dragon Balls found in the search after the story, as in the journey
     */
    public record Member(UUID id, String name, int health, int level, int balls) {
        static final StreamCodec<ByteBuf, Member> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Member::id,
                ByteBufCodecs.STRING_UTF8, Member::name,
                ByteBufCodecs.VAR_INT, Member::health,
                ByteBufCodecs.VAR_INT, Member::level,
                ByteBufCodecs.VAR_INT, Member::balls,
                Member::new);

        public boolean isHere() {
            return health >= 0;
        }
    }

    public static final Type<PartyPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "party"));
    public static final StreamCodec<ByteBuf, PartyPayload> STREAM_CODEC = StreamCodec.composite(
            Member.STREAM_CODEC.apply(ByteBufCodecs.list(16)), PartyPayload::members,
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), PartyPayload::invitedBy,
            ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), PartyPayload::challenger,
            ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), PartyPayload::dueling,
            PartyPayload::new);

    @Override
    public Type<PartyPayload> type() {
        return TYPE;
    }
}
