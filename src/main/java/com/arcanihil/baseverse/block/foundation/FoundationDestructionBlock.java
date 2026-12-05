package com.arcanihil.baseverse.block.foundation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

/**
 * Crimson light block that periodically shatters nearby breakable blocks with scarlet cracks.
 */
public class FoundationDestructionBlock extends Block {
    private static final DustParticleOptions SCARLET_DUST =
            new DustParticleOptions(new Vector3f(1.0F, 0.14F, 0.23F), 1.4F);
    private static final int RADIUS = 3;
    private static final int TICK_INTERVAL = 12;

    public FoundationDestructionBlock(Properties properties) {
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
        // Emit scarlet light particles around the block
        for (int i = 0; i < 6; i++) {
            double px = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 1.4;
            double py = pos.getY() + 0.5 + (random.nextDouble() - 0.5) * 1.4;
            double pz = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 1.4;
            level.sendParticles(SCARLET_DUST, px, py, pz, 1, 0, 0, 0, 0);
        }

        // Try breaking a nearby destructible block with scarlet crack particles
        for (int attempt = 0; attempt < 6; attempt++) {
            int dx = random.nextIntBetweenInclusive(-RADIUS, RADIUS);
            int dy = random.nextIntBetweenInclusive(-RADIUS, RADIUS);
            int dz = random.nextIntBetweenInclusive(-RADIUS, RADIUS);
            if (dx == 0 && dy == 0 && dz == 0) {
                continue;
            }
            BlockPos targetPos = pos.offset(dx, dy, dz);
            BlockState targetState = level.getBlockState(targetPos);
            if (!targetState.isAir()
                    && targetState.getFluidState().isEmpty()
                    && targetState.getDestroySpeed(level, targetPos) >= 0.0F) {
                spawnCrackLine(level, pos, targetPos);
                level.destroyBlock(targetPos, true);
                break;
            }
        }

        level.scheduleTick(pos, this, TICK_INTERVAL);
    }

    private static void spawnCrackLine(ServerLevel level, BlockPos from, BlockPos to) {
        int steps = 8;
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            double x = from.getX() + 0.5 + (to.getX() - from.getX()) * t;
            double y = from.getY() + 0.5 + (to.getY() - from.getY()) * t;
            double z = from.getZ() + 0.5 + (to.getZ() - from.getZ()) * t;
            level.sendParticles(SCARLET_DUST, x, y, z, 2, 0.08, 0.08, 0.08, 0.0);
        }
    }
}
