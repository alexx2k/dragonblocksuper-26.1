package com.alex2k.dragonblocksuper.network;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.player.data.Journey;
import com.alex2k.dragonblocksuper.player.data.PlayerDataHelper;
import com.alex2k.dragonblocksuper.story.Chapter;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;

/** The end of a chapter, and how it went. */
public record ChapterResultsPayload(int chapter, int playTicks, int level, int fights, int defeated, int moves, int perfectBlocks)
        implements CustomPacketPayload {
    public static final Type<ChapterResultsPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "chapter_results"));
    public static final StreamCodec<ByteBuf, ChapterResultsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ChapterResultsPayload::chapter,
            ByteBufCodecs.VAR_INT, ChapterResultsPayload::playTicks,
            ByteBufCodecs.VAR_INT, ChapterResultsPayload::level,
            ByteBufCodecs.VAR_INT, ChapterResultsPayload::fights,
            ByteBufCodecs.VAR_INT, ChapterResultsPayload::defeated,
            ByteBufCodecs.VAR_INT, ChapterResultsPayload::moves,
            ByteBufCodecs.VAR_INT, ChapterResultsPayload::perfectBlocks,
            ChapterResultsPayload::new);

    public static ChapterResultsPayload of(ServerPlayer player, Chapter chapter) {
        var journey = Journey.of(player);
        return new ChapterResultsPayload(chapter.number(), player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)),
                PlayerDataHelper.get(player).getLevel(), journey.totalWins(),
                player.getStats().getValue(Stats.CUSTOM.get(Stats.MOB_KILLS)), journey.movesUsed(),
                journey.perfectBlocks());
    }

    @Override
    public Type<ChapterResultsPayload> type() {
        return TYPE;
    }
}
