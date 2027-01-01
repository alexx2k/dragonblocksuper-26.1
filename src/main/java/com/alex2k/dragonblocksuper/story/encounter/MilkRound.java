package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.player.flight.FlightMode;
import com.alex2k.dragonblocksuper.story.StorySites;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

/** Roshi's morning run: milk for every door in the village, on foot and against the clock. */
final class MilkRound extends Encounter {
    static final int STOPS = 6;
    private static final int LOOK_AROUND = 36;
    private static final int LOOK_UP = 12;
    private static final double APART = 9;
    /** How far out from a door the sky shows, as roofs hang over. */
    private static final int PAST_ROOF = 3;
    private static final double AT_DOOR = 2.2;
    /** Blocks a second a beginner keeps up with a heavy shell on, and how much longer streets are than straight lines. */
    private static final double PACE = 4.4;
    private static final double DETOUR = 1.35;
    private static final int TICKS_PER_STOP = 30;
    private static final int HEAD_START = 60;
    private static final int REST_TICKS = 80;
    private static final double START_AGAIN = 10;
    private static final DustParticleOptions MILK = new DustParticleOptions(0xFFFFFF, 1.6F);

    private List<Vec3> route = List.of();
    private int left;
    private int rest;

    MilkRound(ServerLevel level, Identifier site, BlockPos middle) {
        super(level, site, middle);
    }

    @Override
    protected void begin() {
        if (route.isEmpty()) {
            loadAround(LOOK_AROUND);
            route = route();
        }
        setCount(0);
        runningTicks = 0;
        left = HEAD_START + route.size() * TICKS_PER_STOP;
        Vec3 from = middle.getBottomCenter();
        for (Vec3 stop : route) {
            left += (int) (stop.distanceTo(from) * DETOUR / PACE * 20);
            from = stop;
        }
    }

    @Override
    protected void fight(List<ServerPlayer> participants) {
        if (rest > 0) {
            waitForStart(participants);
            return;
        }
        if (--left <= 0) {
            rest = REST_TICKS;
            participants.forEach(player -> player.sendOverlayMessage(
                    Component.translatable("message.dragonblocksuper.milk_round.late")));
            level.playSound(null, participants.getFirst().blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1, 1);
            return;
        }
        Vec3 next = route.get(count());
        for (var player : participants) {
            if (player.position().distanceTo(next) < AT_DOOR && onFoot(player)) {
                deliver(next);
                return;
            }
        }
        if (runningTicks % 5 == 0) {
            participants.forEach(player -> show(player, next));
        }
    }

    private static boolean onFoot(ServerPlayer player) {
        return !player.isPassenger() && !player.getAbilities().flying && FlightMode.of(player) == FlightMode.NONE;
    }

    private void waitForStart(List<ServerPlayer> participants) {
        Vec3 start = middle.getBottomCenter();
        if (rest > 1) {
            rest--;
            return;
        }
        if (participants.stream().anyMatch(player -> player.position().distanceTo(start) < START_AGAIN)) {
            rest = 0;
            begin();
        } else if (level.getGameTime() % 10 == 0) {
            participants.forEach(player -> player.sendOverlayMessage(Component.translatable(
                    "message.dragonblocksuper.milk_round.again", arrowTo(player, start),
                    Math.round(player.position().distanceTo(start)))));
        }
    }

    private void deliver(Vec3 at) {
        setCount(count() + 1);
        level.playSound(null, BlockPos.containing(at), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1, 1.2F);
        level.playSound(null, BlockPos.containing(at), ModSounds.STORY_QUEST_STEP.get(), SoundSource.PLAYERS, 0.5F,
                0.9F + count() * 0.1F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y + 1, at.z, 10, 0.4, 0.5, 0.4, 0);
        if (count() == route.size()) {
            succeed();
        }
    }

    private void show(ServerPlayer player, Vec3 next) {
        player.sendOverlayMessage(onFoot(player) ? Component.translatable("message.dragonblocksuper.milk_round.next",
                count() + 1, route.size(), arrowTo(player, next), Math.round(player.position().distanceTo(next)), left / 20)
                : Component.translatable("message.dragonblocksuper.milk_round.on_foot"));
        for (double up = 0.2; up < 5; up += 0.4) {
            level.sendParticles(player, MILK, true, true, next.x, next.y + up, next.z, 1, 0.05, 0, 0.05, 0);
        }
    }

    /** From door to door, always the nearest next. Places around the middle where there are too few doors. */
    private List<Vec3> route() {
        var found = doors();
        for (int i = 0; found.size() < STOPS && i < 24; i++) {
            float angle = i * 2.4F;
            int distance = 12 + i;
            StorySites.dryGround(level, middle.getX() + Math.round(Mth.cos(angle) * distance),
                    middle.getZ() + Math.round(Mth.sin(angle) * distance)).map(Vec3::atBottomCenterOf)
                    .filter(spot -> Math.abs(spot.y - middle.getY()) < LOOK_UP && isApart(found, spot)).ifPresent(found::add);
        }
        if (found.isEmpty()) {
            found.add(StorySites.standingSpot(level, middle.offset(6, 0, 0)));
        }
        var ordered = new ArrayList<Vec3>();
        Vec3 from = middle.getBottomCenter();
        while (!found.isEmpty() && ordered.size() < STOPS) {
            Vec3 here = from;
            Vec3 next = found.stream().min(java.util.Comparator.comparingDouble(here::distanceToSqr)).orElseThrow();
            found.remove(next);
            ordered.add(next);
            from = next;
        }
        return List.copyOf(ordered);
    }

    private static boolean isApart(List<Vec3> known, Vec3 spot) {
        return known.stream().allMatch(other -> other.distanceTo(spot) >= APART);
    }

    private List<Vec3> doors() {
        var found = new ArrayList<Vec3>();
        for (BlockPos pos : BlockPos.withinManhattan(middle, LOOK_AROUND, LOOK_UP, LOOK_AROUND)) {
            if (!level.isLoaded(pos)) {
                continue;
            }
            var state = level.getBlockState(pos);
            if (!state.is(BlockTags.WOODEN_DOORS) || !(state.getBlock() instanceof DoorBlock)
                    || state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) != DoubleBlockHalf.LOWER) {
                continue;
            }
            // Doors are placed from outside, so they face in.
            Direction out = state.getValue(DoorBlock.FACING).getOpposite();
            for (Direction side : new Direction[]{out, out.getOpposite()}) {
                Vec3 spot = StorySites.standingSpot(level, pos.relative(side));
                // Anyone running past has to be able to get there.
                if (Math.abs(spot.y - pos.getY()) <= 1.5 && level.canSeeSky(pos.relative(side, PAST_ROOF).above(2))) {
                    if (isApart(found, spot)) {
                        found.add(spot);
                    }
                    break;
                }
            }
        }
        return found;
    }
}
