package com.arcanihil.baseverse.block.foundation;

import com.arcanihil.baseverse.ModBlocks;
import com.arcanihil.baseverse.fluid.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

import java.util.ArrayList;
import java.util.List;

/**
 * Block that infinitely spreads by generating 1 copy of itself in an adjacent
 * replaceable position per tick cycle, without overwriting Primordial fluid.
 */
public class FoundationCreationBlock extends Block {
    private static final int TICK_INTERVAL = 20;
    private static volatile boolean spreadEnabled = true;

    public FoundationCreationBlock(Properties properties) {
        super(properties);
    }

    public static boolean isSpreadEnabled() {
        return spreadEnabled;
    }

    public static void setSpreadEnabled(boolean enabled) {
        spreadEnabled = enabled;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!level.isClientSide && spreadEnabled) {
            level.scheduleTick(pos, this, TICK_INTERVAL);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!spreadEnabled) {
            return;
        }

        List<BlockPos> candidates = new ArrayList<>(6);
        for (Direction dir : Direction.values()) {
            BlockPos target = pos.relative(dir);
            if (canSpreadTo(level, target)) {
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

    public static boolean canSpreadTo(ServerLevel level, BlockPos target) {
        BlockState state = level.getBlockState(target);
        if (!state.canBeReplaced()) {
            return false;
        }
        FluidState fluidState = state.getFluidState();
        return !state.is(ModBlocks.FOUNDATION_PRIMORDIAL.get())
                && fluidState.getType() != ModFluids.SOURCE_PRIMORDIAL.get()
                && fluidState.getType() != ModFluids.FLOWING_PRIMORDIAL.get();
    }
}
