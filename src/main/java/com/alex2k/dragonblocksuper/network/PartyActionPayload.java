package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.party.Duels;
import com.alex2k.dragonblocksuper.party.Parties;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A button of the party screen. The server checks everything again. */
public record PartyActionPayload(Action action, UUID about) implements CustomPacketPayload {
    /** Order is part of the protocol. */
    public enum Action { INVITE, JOIN, DECLINE, LEAVE, DISMISS, CHALLENGE, FIGHT, REFUSE }

    private static final UUID NOBODY = new UUID(0, 0);

    public static final Type<PartyActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "party_action"));
    public static final StreamCodec<ByteBuf, PartyActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(i -> Action.values()[Math.clamp(i, 0, Action.values().length - 1)], Action::ordinal),
            PartyActionPayload::action,
            UUIDUtil.STREAM_CODEC, PartyActionPayload::about,
            PartyActionPayload::new);

    public PartyActionPayload(Action action) {
        this(action, NOBODY);
    }

    @Override
    public Type<PartyActionPayload> type() {
        return TYPE;
    }

    public static void handle(PartyActionPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        var other = player.level().getServer().getPlayerList().getPlayer(payload.about());
        switch (payload.action()) {
            case INVITE -> {
                if (other != null) {
                    Parties.invite(player, other);
                }
            }
            case JOIN -> Parties.answer(player, true);
            case DECLINE -> Parties.answer(player, false);
            case LEAVE -> Parties.leave(player);
            case DISMISS -> Parties.dismiss(player, payload.about());
            case CHALLENGE -> {
                if (other != null) {
                    Duels.challenge(player, other);
                }
            }
            case FIGHT -> Duels.answer(player, true);
            case REFUSE -> Duels.answer(player, false);
        }
    }
}
