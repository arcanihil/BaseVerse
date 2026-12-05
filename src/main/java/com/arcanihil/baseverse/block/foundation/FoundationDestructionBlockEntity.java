package com.arcanihil.baseverse.block.foundation;

import com.arcanihil.baseverse.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

/**
 * Animates jagged scarlet cracks racing from the Destruction block to nearby blocks
 * before shattering them (including bedrock and barriers, excluding Imperianite and Foundations).
 */
public class FoundationDestructionBlockEntity extends BlockEntity {
    private static final DustParticleOptions SCARLET_CORE =
            new DustParticleOptions(new Vector3f(1.0F, 0.14F, 0.23F), 1.5F);
    private static final DustColorTransitionOptions SCARLET_CRACK =
            new DustColorTransitionOptions(new Vector3f(1.0F, 0.12F, 0.22F), new Vector3f(0.35F, 0.0F, 0.06F), 1.4F);

    private static final int RADIUS = 4;
    private static final int TRAVEL_TICKS = 10;

    private BlockPos currentTarget;
    private int progressTick;
    private double jitterX;
    private double jitterZ;

    public FoundationDestructionBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FOUNDATION_DESTRUCTION.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FoundationDestructionBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        RandomSource random = serverLevel.random;

        // Ambient scarlet light aura
        if (serverLevel.getGameTime() % 3 == 0) {
            double px = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 1.3;
            double py = pos.getY() + 0.5 + (random.nextDouble() - 0.5) * 1.3;
            double pz = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 1.3;
            serverLevel.sendParticles(SCARLET_CORE, px, py, pz, 1, 0, 0, 0, 0);
        }

        if (be.currentTarget == null || !isDestructible(serverLevel.getBlockState(be.currentTarget))) {
            be.currentTarget = findTarget(serverLevel, pos, random);
            be.progressTick = 0;
            be.jitterX = (random.nextDouble() - 0.5) * 0.6;
            be.jitterZ = (random.nextDouble() - 0.5) * 0.6;
            return;
        }

        be.progressTick++;
        double t = Math.min(1.0, (double) be.progressTick / TRAVEL_TICKS);

        // Jagged crack tip racing from source to target
        double midWeight = Math.sin(t * Math.PI);
        double tipX = pos.getX() + 0.5 + (be.currentTarget.getX() - pos.getX()) * t + be.jitterX * midWeight;
        double tipY = pos.getY() + 0.5 + (be.currentTarget.getY() - pos.getY()) * t + (random.nextDouble() - 0.5) * 0.15;
        double tipZ = pos.getZ() + 0.5 + (be.currentTarget.getZ() - pos.getZ()) * t + be.jitterZ * midWeight;

        serverLevel.sendParticles(SCARLET_CRACK, tipX, tipY, tipZ, 4, 0.06, 0.06, 0.06, 0.0);

        // Show vanilla crack overlay on the target block as the crack reaches it
        int stage = Math.min(9, (int) (t * 9));
        serverLevel.destroyBlockProgress(pos.hashCode(), be.currentTarget, stage);

        if (be.progressTick >= TRAVEL_TICKS) {
            serverLevel.destroyBlockProgress(pos.hashCode(), be.currentTarget, -1);
            serverLevel.destroyBlock(be.currentTarget, true);
            be.currentTarget = null;
            be.progressTick = 0;
        }
    }

    private static BlockPos findTarget(ServerLevel level, BlockPos origin, RandomSource random) {
        for (int attempt = 0; attempt < 16; attempt++) {
            int dx = random.nextIntBetweenInclusive(-RADIUS, RADIUS);
            int dy = random.nextIntBetweenInclusive(-RADIUS, RADIUS);
            int dz = random.nextIntBetweenInclusive(-RADIUS, RADIUS);
            if (dx == 0 && dy == 0 && dz == 0) {
                continue;
            }
            BlockPos candidate = origin.offset(dx, dy, dz);
            if (isDestructible(level.getBlockState(candidate))) {
                return candidate;
            }
        }
        return null;
    }

    private static boolean isDestructible(BlockState state) {
        if (state.isAir()) {
            return false;
        }
        Block block = state.getBlock();
        return block != ModBlocks.IMPERIANITE_BLOCK.get()
                && block != ModBlocks.FOUNDATION_DESTRUCTION.get()
                && block != ModBlocks.FOUNDATION_IDEAL.get()
                && block != ModBlocks.FOUNDATION_MAXIMUM.get()
                && block != ModBlocks.FOUNDATION_CREATION.get()
                && block != ModBlocks.FOUNDATION_SIN.get()
                && block != ModBlocks.FOUNDATION_SYMMETRY.get()
                && block != ModBlocks.FOUNDATION_HOLINESS.get()
                && block != ModBlocks.FOUNDATION_NOTHINGNESS.get()
                && block != ModBlocks.FOUNDATION_PRIMORDIAL.get();
    }
}
