package com.alex2k.dragonblocksuper.player.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/**
 * What one player has done and seen besides the story itself. Saved, kept on death, and synced to its owner only.
 *
 * @param places      places found, and where they are
 * @param wins        fights won, by encounter
 * @param best        shortest time for each, in ticks
 * @param day         the day {@code today} is about
 * @param today       paid wins of that day, by encounter
 * @param balls       Dragon Balls of this round found so far, one bit for each star count, the lowest for one star
 * @param round       which seven places this player is looking in. Every wish moves them on to new ones
 * @param ballsReturn game time from which the balls can be found, and Shenron called
 */
public record Journey(Map<Identifier, BlockPos> places, Map<Identifier, Integer> wins, Map<Identifier, Integer> best,
                      long day, Map<Identifier, Integer> today, int perfectBlocks, int movesUsed, int balls, int round,
                      long ballsReturn) {
    public static final int BALLS = 7;
    public static final int ALL_BALLS = (1 << BALLS) - 1;
    public static final Journey EMPTY = new Journey(Map.of(), Map.of(), Map.of(), 0, Map.of(), 0, 0, 0, 0, 0);

    private static final Codec<Map<Identifier, Integer>> COUNTS = Codec.unboundedMap(Identifier.CODEC, Codec.INT);
    private static final StreamCodec<ByteBuf, Map<Identifier, Integer>> COUNTS_STREAM =
            ByteBufCodecs.map(HashMap::new, Identifier.STREAM_CODEC, ByteBufCodecs.VAR_INT);

    public static final MapCodec<Journey> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.unboundedMap(Identifier.CODEC, BlockPos.CODEC).optionalFieldOf("places", Map.of())
                    .forGetter(Journey::places),
            COUNTS.optionalFieldOf("wins", Map.of()).forGetter(Journey::wins),
            COUNTS.optionalFieldOf("best", Map.of()).forGetter(Journey::best),
            Codec.LONG.optionalFieldOf("day", 0L).forGetter(Journey::day),
            COUNTS.optionalFieldOf("today", Map.of()).forGetter(Journey::today),
            Codec.INT.optionalFieldOf("perfect_blocks", 0).forGetter(Journey::perfectBlocks),
            Codec.INT.optionalFieldOf("moves_used", 0).forGetter(Journey::movesUsed),
            Codec.intRange(0, ALL_BALLS).optionalFieldOf("balls", 0).forGetter(Journey::balls),
            Codec.INT.optionalFieldOf("round", 0).forGetter(Journey::round),
            Codec.LONG.optionalFieldOf("balls_return", 0L).forGetter(Journey::ballsReturn)
    ).apply(instance, Journey::new));

    public static final StreamCodec<ByteBuf, Journey> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.map(HashMap::new, Identifier.STREAM_CODEC, BlockPos.STREAM_CODEC), Journey::places,
            COUNTS_STREAM, Journey::wins,
            COUNTS_STREAM, Journey::best,
            ByteBufCodecs.VAR_LONG, Journey::day,
            COUNTS_STREAM, Journey::today,
            ByteBufCodecs.VAR_INT, Journey::perfectBlocks,
            ByteBufCodecs.VAR_INT, Journey::movesUsed,
            ByteBufCodecs.VAR_INT, Journey::balls,
            ByteBufCodecs.VAR_INT, Journey::round,
            ByteBufCodecs.VAR_LONG, Journey::ballsReturn,
            Journey::new);

    public static Journey of(Player player) {
        return player.getExistingData(ModAttachments.JOURNEY).orElse(EMPTY);
    }

    public Journey withPlace(Identifier place, BlockPos at) {
        var known = new HashMap<>(places);
        known.put(place, at);
        return new Journey(Map.copyOf(known), wins, best, day, today, perfectBlocks, movesUsed, balls, round, ballsReturn);
    }

    public Journey withWin(Identifier fight, int ticks) {
        var won = new HashMap<>(wins);
        won.merge(fight, 1, Integer::sum);
        var fastest = new HashMap<>(best);
        fastest.merge(fight, ticks, Math::min);
        return new Journey(places, Map.copyOf(won), Map.copyOf(fastest), day, today, perfectBlocks, movesUsed, balls,
                round, ballsReturn);
    }

    /** How often a fight was already paid for on a day. */
    public int paid(Identifier fight, long onDay) {
        return onDay == day ? today.getOrDefault(fight, 0) : 0;
    }

    public Journey withPaid(Identifier fight, long onDay) {
        var paid = new HashMap<>(onDay == day ? today : Map.<Identifier, Integer>of());
        paid.merge(fight, 1, Integer::sum);
        return new Journey(places, wins, best, onDay, Map.copyOf(paid), perfectBlocks, movesUsed, balls, round,
                ballsReturn);
    }

    public Journey withPerfectBlock() {
        return new Journey(places, wins, best, day, today, perfectBlocks + 1, movesUsed, balls, round, ballsReturn);
    }

    public Journey withMoveUsed() {
        return new Journey(places, wins, best, day, today, perfectBlocks, movesUsed + 1, balls, round, ballsReturn);
    }

    public boolean hasBall(int stars) {
        return (balls & 1 << stars - 1) != 0;
    }

    public boolean hasAllBalls() {
        return balls == ALL_BALLS;
    }

    public Journey withBalls(int found) {
        return new Journey(places, wins, best, day, today, perfectBlocks, movesUsed, found, round, ballsReturn);
    }

    public Journey withBallsReturn(long returning) {
        return new Journey(places, wins, best, day, today, perfectBlocks, movesUsed, balls, round, returning);
    }

    /** After a wish: the balls fly off to seven new places and sleep for a while. */
    public Journey withWish(long returning) {
        return new Journey(places, wins, best, day, today, perfectBlocks, movesUsed, 0, round + 1, returning);
    }

    /** Ticks as minutes, rounded up, for people to read. */
    public static int minutes(long ticks) {
        return (int) Math.ceilDiv(Math.max(0, ticks), 60L * 20);
    }

    public int totalWins() {
        return wins.values().stream().mapToInt(Integer::intValue).sum();
    }
}
