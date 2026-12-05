package com.arcanihil.baseverse.block.foundation;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Unbreakable, non-colliding block that entities can walk straight through.
 */
public class FoundationNothingnessBlock extends TransparentBlock {
    public FoundationNothingnessBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return 0;
    }
}
