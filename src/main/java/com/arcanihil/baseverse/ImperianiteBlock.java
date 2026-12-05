package com.arcanihil.baseverse;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Unbreakable wireframe-like block that lets all light pass through like glass.
 */
public class ImperianiteBlock extends TransparentBlock {
    public ImperianiteBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return 0;
    }
}
