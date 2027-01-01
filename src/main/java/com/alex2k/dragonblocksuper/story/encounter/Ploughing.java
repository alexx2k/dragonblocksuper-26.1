package com.alex2k.dragonblocksuper.story.encounter;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ModSounds;
import com.alex2k.dragonblocksuper.story.StorySites;
import com.alex2k.dragonblocksuper.world.BrokenGround;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Roshi's other chore: a field to plough with bare hands. Digging a marked block turns it over. Some hide stones and
 * need it twice. The ground is as it was a few minutes later.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
final class Ploughing extends Encounter {
    static final int TILES = 20;
    private static final int ACROSS = 5;
    private static final int LOOK_AROUND = 24;
    private static final int STONY_EVERY = 4;
    private static final int RESTORE_TICKS = 4 * 60 * 20;
    private static final DustParticleOptions MARK = new DustParticleOptions(0xFFCF36, 1.1F);
    private static Ploughing active;

    private final Set<BlockPos> field = new HashSet<>();
    private final Set<BlockPos> stony = new HashSet<>();

    Ploughing(ServerLevel level, Identifier site, BlockPos middle) {
        super(level, site, middle);
    }

    @Override
    protected void begin() {
        active = this;
        loadAround(LOOK_AROUND + ACROSS);
        mark();
    }

    /** The patch nearest to the middle with the most ground that can be turned. */
    private void mark() {
        List<BlockPos> best = List.of();
        double bestWorth = 0;
        for (int x = -LOOK_AROUND; x <= LOOK_AROUND; x += 2) {
            for (int z = -LOOK_AROUND; z <= LOOK_AROUND; z += 2) {
                var found = patch(middle.offset(x, 0, z));
                double worth = Math.min(TILES, found.size()) * 100 - Mth.length(x, z);
                if (!found.isEmpty() && (best.isEmpty() || worth > bestWorth)) {
                    best = found;
                    bestWorth = worth;
                }
            }
        }
        best.stream().limit(TILES).forEach(field::add);
        int i = 0;
        for (BlockPos pos : field) {
            if (i++ % STONY_EVERY == 0) {
                stony.add(pos);
            }
        }
        if (!field.isEmpty()) {
            setCount(TILES - field.size());
        }
    }

    private List<BlockPos> patch(BlockPos corner) {
        var found = new ArrayList<BlockPos>();
        int height = Integer.MIN_VALUE;
        for (int x = 0; x < ACROSS; x++) {
            for (int z = 0; z < ACROSS; z++) {
                var ground = StorySites.dryGround(level, corner.getX() + x, corner.getZ() + z).map(BlockPos::below);
                if (ground.isEmpty() || Math.abs(ground.get().getY() - middle.getY()) > 8
                        || !BrokenGround.canTurn(level, ground.get())) {
                    continue;
                }
                if (height == Integer.MIN_VALUE) {
                    height = ground.get().getY();
                }
                if (Math.abs(ground.get().getY() - height) <= 1) {
                    found.add(ground.get());
                }
            }
        }
        return found;
    }

    @Override
    protected void fight(List<ServerPlayer> participants) {
        if (field.isEmpty()) {
            // Only when there is no ground to dig at all, as the last tile wins at once.
            if (runningTicks % 20 == 0) {
                participants.forEach(player -> player.sendOverlayMessage(
                        Component.translatable("message.dragonblocksuper.ploughing.no_ground")));
            }
            return;
        }
        // What something else changed in the meantime needs no more work.
        field.removeIf(pos -> !BrokenGround.canTurn(level, pos) && !level.getBlockState(pos).is(Blocks.COARSE_DIRT));
        setCount(TILES - field.size());
        if (field.isEmpty()) {
            succeed();
            return;
        }
        if (runningTicks % 10 != 0) {
            return;
        }
        for (var player : participants) {
            BlockPos nearest = field.stream().min(java.util.Comparator.comparingDouble(pos -> pos.distToCenterSqr(player.position())))
                    .orElse(null);
            if (nearest != null) {
                player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.ploughing.next", field.size(),
                        arrowTo(player, nearest.getCenter()), Math.round(player.position().distanceTo(nearest.getCenter()))));
            }
            for (BlockPos pos : field) {
                level.sendParticles(player, MARK, false, false, pos.getX() + 0.5, pos.getY() + 1.15, pos.getZ() + 0.5, 2,
                        0.25, 0.02, 0.25, 0);
            }
        }
    }

    private void dig(ServerPlayer player, BlockPos pos, BlockState state) {
        if (!player.getMainHandItem().isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.dragonblocksuper.ploughing.by_hand"));
            return;
        }
        boolean stones = stony.remove(pos) && !state.is(Blocks.COARSE_DIRT);
        BrokenGround.turn(level, pos, stones ? Blocks.COARSE_DIRT.defaultBlockState()
                : Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE), RESTORE_TICKS);
        if (stones) {
            level.playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 1, 0.8F);
            return;
        }
        field.remove(pos);
        setCount(TILES - field.size());
        level.playSound(null, pos, SoundEvents.HOE_TILL, SoundSource.BLOCKS, 1, 1);
        if (field.isEmpty()) {
            level.playSound(null, pos, ModSounds.STORY_QUEST_STEP.get(), SoundSource.PLAYERS, 0.7F, 1.2F);
            succeed();
        }
    }

    @SubscribeEvent
    public static void dig(BlockEvent.BreakEvent event) {
        if (active == null || !active.running || active.succeeded || !(event.getPlayer() instanceof ServerPlayer player)
                || event.getLevel() != active.level || !active.field.contains(event.getPos())
                || !Encounters.takesPart(player, active)) {
            return;
        }
        event.setCanceled(true);
        active.dig(player, event.getPos().immutable(), event.getState());
    }

    @Override
    protected void end(boolean won) {
        if (active == this) {
            active = null;
        }
    }
}
