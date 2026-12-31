package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.story.Quest;
import com.alex2k.dragonblocksuper.story.Quests;
import com.alex2k.dragonblocksuper.story.StorySites;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;

/** What the tracker and the Quests page need to know: the quests, and where their sites are. */
public record StorySyncPayload(Map<Identifier, Quest> quests, Map<Identifier, BlockPos> sites)
        implements CustomPacketPayload {
    public static final Type<StorySyncPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "story_sync"));

    public static final StreamCodec<ByteBuf, StorySyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.map(LinkedHashMap::new, Identifier.STREAM_CODEC, ByteBufCodecs.fromCodec(Quest.CODEC)),
            StorySyncPayload::quests,
            ByteBufCodecs.map(HashMap::new, Identifier.STREAM_CODEC, BlockPos.STREAM_CODEC), StorySyncPayload::sites,
            StorySyncPayload::new);

    public static StorySyncPayload of(MinecraftServer server) {
        return new StorySyncPayload(Quests.all(), StorySites.positions(server));
    }

    @Override
    public Type<StorySyncPayload> type() {
        return TYPE;
    }
}
