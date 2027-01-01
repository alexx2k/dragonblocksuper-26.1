package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.sense.KiSense.Feeling;
import com.alex2k.dragonblocksuper.player.sense.KiSense.Presence;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** Everyone a player feels with their Ki sense right now. */
public record SensedPayload(List<Presence> around) implements CustomPacketPayload {
    public static final Type<SensedPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "sensed"));
    private static final StreamCodec<RegistryFriendlyByteBuf, Presence> PRESENCE = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Presence::entity,
            Vec3.STREAM_CODEC, Presence::position,
            ByteBufCodecs.idMapper(i -> Feeling.values()[Math.clamp(i, 0, Feeling.values().length - 1)], Feeling::ordinal),
            Presence::feeling,
            ByteBufCodecs.VAR_INT, Presence::power,
            ByteBufCodecs.VAR_INT, Presence::health,
            ByteBufCodecs.BOOL, Presence::friend,
            ComponentSerialization.OPTIONAL_STREAM_CODEC, Presence::name,
            Presence::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, SensedPayload> STREAM_CODEC =
            PRESENCE.apply(ByteBufCodecs.list()).map(SensedPayload::new, SensedPayload::around);

    @Override
    public Type<SensedPayload> type() {
        return TYPE;
    }
}
