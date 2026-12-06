package com.arcanihil.baseverse.block.foundation;

import com.arcanihil.baseverse.BaseVerseConfig;
import com.arcanihil.baseverse.ModBlocks;
import com.arcanihil.baseverse.ModGameRules;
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
 * Block that spreads by generating copies in adjacent replaceable positions,
 * capped globally per tick across the world via GameRule & ModConfig.
 */
public class FoundationCreationBlock extends Block {
    private static final int TICK_INTERVAL = 20;
    private static long lastSpreadGameTime = Long.MIN_VALUE;
    private static int createdThisTick = 0;

    public FoundationCreationBlock(Properties properties) {
        super(properties);
    }

    public static boolean isSpreadEnabled(ServerLevel level) {
        return BaseVerseConfig.CREATION_SPREAD_ENABLED.get()
                && level.getGameRules().getBoolean(ModGameRules.CREATION_SPREAD);
    }

    public static int getMaxPerTick(ServerLevel level) {
        int cfg = BaseVerseConfig.CREATION_MAX_PER_TICK.get();
        int rule = level.getGameRules().getInt(ModGameRules.CREATION_MAX_PER_TICK);
        return Math.max(0, Math.min(cfg, rule));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!level.isClientSide) {
            level.scheduleTick(pos, this, TICK_INTERVAL);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!isSpreadEnabled(level)) {
            if (hasSpreadCandidate(level, pos)) {
                level.scheduleTick(pos, this, TICK_INTERVAL + random.nextInt(10));
            }
            return;
        }

        int maxPerTick = getMaxPerTick(level);
        if (maxPerTick <= 0) {
            level.scheduleTick(pos, this, TICK_INTERVAL + random.nextInt(5));
            return;
        }

        long now = level.getGameTime();
        if (now != lastSpreadGameTime) {
            lastSpreadGameTime = now;
            createdThisTick = 0;
        }

        if (createdThisTick >= maxPerTick) {
            // World-wide cap for this tick reached; try again on a staggered cycle
            level.scheduleTick(pos, this, TICK_INTERVAL + random.nextInt(6));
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

        createdThisTick++;
        BlockPos chosen = candidates.get(random.nextInt(candidates.size()));
        level.setBlockAndUpdate(chosen, defaultBlockState());

        if (candidates.size() > 1) {
            level.scheduleTick(pos, this, TICK_INTERVAL);
        }
    }

    private static boolean hasSpreadCandidate(ServerLevel level, BlockPos pos) {
        for (Direction dir : Direction.values()) {
            if (canSpreadTo(level, pos.relative(dir))) {
                return true;
            }
        }
        return false;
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
