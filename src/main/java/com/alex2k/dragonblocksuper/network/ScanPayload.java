package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.item.ScouterItem;
import com.alex2k.dragonblocksuper.player.stat.PowerLevel;
import com.alex2k.dragonblocksuper.player.state.PlayerStateHelper;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Asks what a worn scouter reads on someone in view, or on the wearer. */
public record ScanPayload(int entity) implements CustomPacketPayload {
    public static final double RANGE = 64;
    public static final Type<ScanPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "scan"));

    public static final StreamCodec<ByteBuf, ScanPayload> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.map(ScanPayload::new, ScanPayload::entity);

    @Override
    public Type<ScanPayload> type() {
        return TYPE;
    }

    public static void handle(ScanPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !player.isAlive()
                || ScouterItem.worn(player).isEmpty()
                || !(player.level().getEntity(payload.entity()) instanceof LivingEntity target) || !target.isAlive()
                || !PlayerStateHelper.get(player).mayScan(player.level().getGameTime())) {
            return;
        }
        if (target == player || !target.isInvisibleTo(player) && !target.isSpectator()
                && player.distanceToSqr(target) <= RANGE * RANGE && player.hasLineOfSight(target)) {
            PacketDistributor.sendToPlayer(player, new PowerReadingPayload(target.getId(), PowerLevel.of(target)));
        }
    }
}
