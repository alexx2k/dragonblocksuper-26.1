package com.alex2k.dragonblocksuper.world;

import com.alex2k.dragonblocksuper.DragonBlockSuper;
import com.alex2k.dragonblocksuper.ServerConfig;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Craters that close again. Only natural blocks from a tag break, they drop nothing, and each comes back by itself. What
 * is missing is saved with the world, so a restart in between loses nothing.
 */
@EventBusSubscriber(modid = DragonBlockSuper.MODID)
public final class BrokenGround {
    public static final TagKey<Block> BREAKS = TagKey.create(Registries.BLOCK,
            Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "breaks_in_fights"));
    private static final Set<Block> TURNS = Set.of(Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.SAND, Blocks.RED_SAND,
            Blocks.PODZOL, Blocks.SNOW_BLOCK, Blocks.MYCELIUM);
    private static final float LARGEST = 4;
    /** More than this at once in one dimension and nothing else breaks for now. */
    private static final int MOST = 4000;
    /** Tells clients, and keeps everything around from reacting. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    /** @param turned whether another block stands there meanwhile, which makes way when the time comes */
    private record Missing(BlockPos pos, BlockState state, long due, boolean turned) {
        Missing(BlockPos pos, BlockState state, long due) {
            this(pos, state, due, false);
        }

        static final Codec<Missing> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(Missing::pos),
                BlockState.CODEC.fieldOf("state").forGetter(Missing::state),
                Codec.LONG.fieldOf("due").forGetter(Missing::due),
                Codec.BOOL.optionalFieldOf("turned", false).forGetter(Missing::turned)).apply(instance, Missing::new));
    }

    private static final class Saved extends SavedData {
        static final Codec<Saved> CODEC = Missing.CODEC.listOf().fieldOf("missing").codec()
                .xmap(Saved::new, saved -> List.copyOf(saved.missing));
        static final SavedDataType<Saved> TYPE = new SavedDataType<>(
                Identifier.fromNamespaceAndPath(DragonBlockSuper.MODID, "broken_ground"), () -> new Saved(List.of()), CODEC);
        final List<Missing> missing;

        Saved(List<Missing> missing) {
            this.missing = new ArrayList<>(missing);
        }
    }

    private BrokenGround() {
    }

    /**
     * Breaks the natural ground around a point for a while. Does nothing where the player may not build.
     *
     * @param radius in blocks, 4 at most
     * @param player who caused it, so mods that protect land can refuse
     */
    public static void crater(ServerLevel level, Vec3 middle, float radius, ServerPlayer player) {
        radius = Math.min(radius, LARGEST);
        var saved = level.getDataStorage().computeIfAbsent(Saved.TYPE);
        var around = new AABB(middle, middle).inflate(radius + 1);
        if (!ServerConfig.BREAK_GROUND.get() || saved.missing.size() > MOST || !player.mayBuild()
                || !level.getEntitiesOfClass(HangingEntity.class, around).isEmpty()) {
            return;
        }
        var random = level.getRandom();
        var found = new ArrayList<BlockPos>();
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(middle.subtract(radius, radius, radius)),
                BlockPos.containing(middle.add(radius, radius, radius)))) {
            // A ragged edge.
            if (Vec3.atCenterOf(pos).distanceTo(middle) < radius - random.nextFloat() * 0.45F && mayBreak(level, pos, player)) {
                found.add(pos.immutable());
                // What grows on top goes with it, instead of hanging in the air.
                for (BlockPos top = pos.above(); isPlant(level, top); top = top.above()) {
                    if (!found.contains(top)) {
                        found.add(top);
                    }
                }
            }
        }
        if (found.isEmpty()) {
            return;
        }
        // From the top, so nothing stands on what is already gone.
        found.sort(Comparator.comparingInt((BlockPos pos) -> pos.getY()).reversed());
        long due = level.getGameTime() + ServerConfig.REPAIR_SECONDS.get() * 20L;
        int lowest = found.getLast().getY();
        for (BlockPos pos : List.copyOf(found)) {
            var state = level.getBlockState(pos);
            if (state.isAir() || !state.is(BREAKS)) {
                continue;
            }
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET);
            // It closes from the bottom up.
            saved.missing.add(new Missing(pos, state, due + (pos.getY() - lowest) * 8L + random.nextInt(8)));
            if (random.nextInt(3) == 0) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.8,
                        pos.getZ() + 0.5, 8, 0.4, 0.3, 0.4, 0.25);
            }
        }
        saved.setDirty();
    }

    /** Natural ground without anything on it that would notice. */
    public static boolean canTurn(ServerLevel level, BlockPos pos) {
        var above = level.getBlockState(pos.above());
        return TURNS.contains(level.getBlockState(pos).getBlock())
                && (above.isAir() || above.is(BREAKS) && above.getCollisionShape(level, pos.above()).isEmpty());
    }

    /** Swaps a block of ground for another for a while, with what grows on it. Asking again keeps the first original. */
    public static void turn(ServerLevel level, BlockPos pos, BlockState into, int ticks) {
        var saved = level.getDataStorage().computeIfAbsent(Saved.TYPE);
        long due = level.getGameTime() + ticks;
        if (saved.missing.stream().noneMatch(missing -> missing.turned() && missing.pos().equals(pos))) {
            saved.missing.add(new Missing(pos, level.getBlockState(pos), due, true));
            for (BlockPos top = pos.above(); isPlant(level, top); top = top.above()) {
                saved.missing.add(new Missing(top, level.getBlockState(top), due + 10 + top.getY() - pos.getY()));
                level.setBlock(top, Blocks.AIR.defaultBlockState(), QUIET);
            }
            saved.setDirty();
        }
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(level.getBlockState(pos)));
        level.setBlock(pos, into, QUIET);
    }

    private static boolean isPlant(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return !state.isAir() && state.is(BREAKS) && state.getCollisionShape(level, pos).isEmpty();
    }

    private static boolean mayBreak(ServerLevel level, BlockPos pos, ServerPlayer player) {
        var state = level.getBlockState(pos);
        if (state.isAir() || !state.is(BREAKS) || state.hasBlockEntity() || !level.mayInteract(player, pos)) {
            return false;
        }
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            var beside = level.getBlockState(next);
            // Water would run in, and a torch, a rail or a crop would lose its hold.
            if (!beside.getFluidState().isEmpty() || !beside.isAir() && !beside.is(BREAKS)
                    && !beside.isCollisionShapeFullBlock(level, next)) {
                return false;
            }
        }
        // A wall or floor someone laid on the ground keeps what is under it.
        var above = level.getBlockState(pos.above());
        return (above.isAir() || above.is(BREAKS))
                && !NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled();
    }

    @SubscribeEvent
    public static void repair(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 2 != 0) {
            return;
        }
        var saved = level.getDataStorage().get(Saved.TYPE);
        if (saved == null || saved.missing.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        var later = new ArrayList<Missing>();
        boolean changed = saved.missing.removeIf(missing -> {
            if (missing.due() > now || !level.isLoaded(missing.pos())) {
                return false;
            }
            var pos = missing.pos();
            var state = missing.state();
            if (!missing.turned() && !state.getCollisionShape(level, pos).isEmpty()
                    && !level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty()) {
                // Never into someone. It waits until they step aside.
                later.add(new Missing(pos, state, now + 10, missing.turned()));
                return true;
            }
            // Whatever was built there since stays.
            var there = level.getBlockState(pos);
            if (missing.turned() ? there.is(Blocks.FARMLAND) || there.is(Blocks.COARSE_DIRT) || there.is(Blocks.DIRT)
                    : there.canBeReplaced()) {
                level.setBlock(pos, state, QUIET);
                if (level.getRandom().nextInt(4) == 0) {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 1,
                            pos.getZ() + 0.5, 4, 0.3, 0.1, 0.3, 0.05);
                }
            }
            return true;
        });
        if (changed) {
            saved.missing.addAll(later);
            saved.setDirty();
        }
    }

    /** How many blocks are still missing. For tests. */
    public static int missing(ServerLevel level) {
        var saved = level.getDataStorage().get(Saved.TYPE);
        return saved == null ? 0 : saved.missing.size();
    }
}
