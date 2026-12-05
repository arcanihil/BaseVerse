package com.arcanihil.baseverse.block.foundation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Block that generates copies of itself around itself up to a safe spread depth.
 */
public class FoundationCreationBlock extends Block {
    public static final int MAX_SPREAD = 3;
    public static final IntegerProperty SPREAD = IntegerProperty.create("spread", 0, MAX_SPREAD);
    private static final int TICK_INTERVAL = 15;

    public FoundationCreationBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SPREAD, MAX_SPREAD));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SPREAD);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!level.isClientSide && state.getValue(SPREAD) > 0) {
            level.scheduleTick(pos, this, TICK_INTERVAL);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int spread = state.getValue(SPREAD);
        if (spread <= 0) {
            return;
        }

        Direction[] dirs = Direction.values();
        Direction chosen = dirs[random.nextInt(dirs.length)];
        BlockPos target = pos.relative(chosen);
        if (level.getBlockState(target).canBeReplaced()) {
            level.setBlockAndUpdate(target, defaultBlockState().setValue(SPREAD, spread - 1));
        }

        // Continue spreading if any adjacent space is still replaceable
        for (Direction dir : dirs) {
            if (level.getBlockState(pos.relative(dir)).canBeReplaced()) {
                level.scheduleTick(pos, this, TICK_INTERVAL);
                break;
            }
        }
    }
}
