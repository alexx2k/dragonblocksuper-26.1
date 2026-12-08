package com.alex2k.dragonblocksuper.block;

import com.alex2k.dragonblocksuper.entity.ModEntities;
import com.alex2k.dragonblocksuper.entity.SaibamanEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class SaibamanPlantBlock extends VegetationBlock {
    private static final MapCodec<SaibamanPlantBlock> CODEC = simpleCodec(SaibamanPlantBlock::new);
    private static final int STAGE_TICKS = 20;
    private static final int MATURE_AGE = 2;
    private static final IntegerProperty AGE = IntegerProperty.create("age", 0, MATURE_AGE);
    private static final VoxelShape[] SHAPES = {
            Block.box(5, 0, 5, 11, 4, 11),
            Block.box(4, 0, 4, 12, 8, 12),
            Block.box(3, 0, 3, 13, 14, 13)
    };

    public SaibamanPlantBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AGE, 0));
    }

    @Override
    protected MapCodec<SaibamanPlantBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(BlockTags.DIRT) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.FARMLAND);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(AGE)];
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level instanceof ServerLevel server && !oldState.is(this)) {
            server.scheduleTick(pos, this, STAGE_TICKS);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int age = state.getValue(AGE);
        if (age < MATURE_AGE) {
            level.setBlock(pos, state.setValue(AGE, age + 1), Block.UPDATE_CLIENTS);
        } else if (hatch(level, pos)) {
            level.removeBlock(pos, false);
            return;
        }
        level.scheduleTick(pos, this, STAGE_TICKS);
    }

    private boolean hatch(ServerLevel level, BlockPos pos) {
        if (level.getDifficulty() == Difficulty.PEACEFUL
                || !level.getWorldBorder().isWithinBounds(pos)) {
            return false;
        }
        SaibamanEntity saibaman = ModEntities.SAIBAMAN.get().create(level, EntitySpawnReason.TRIGGERED);
        if (saibaman == null) {
            return false;
        }
        saibaman.snapTo(pos, level.getRandom().nextFloat() * 360.0F, 0.0F);
        return level.noCollision(saibaman) && level.isUnobstructed(saibaman)
                && level.addFreshEntity(saibaman);
    }
}
