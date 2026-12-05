package com.arcanihil.baseverse.block.foundation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Block that infinitely spreads by generating 1 copy of itself in an adjacent
 * replaceable position per tick cycle.
 */
public class FoundationCreationBlock extends Block {
    private static final int TICK_INTERVAL = 20;

    public FoundationCreationBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!level.isClientSide) {
            level.scheduleTick(pos, this, TICK_INTERVAL);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        List<BlockPos> candidates = new ArrayList<>(6);
        for (Direction dir : Direction.values()) {
            BlockPos target = pos.relative(dir);
            if (level.getBlockState(target).canBeReplaced()) {
                candidates.add(target);
            }
        }

        if (candidates.isEmpty()) {
            return;
        }

        BlockPos chosen = candidates.get(random.nextInt(candidates.size()));
        level.setBlockAndUpdate(chosen, defaultBlockState());

        if (candidates.size() > 1) {
            level.scheduleTick(pos, this, TICK_INTERVAL);
        }
    }
}
