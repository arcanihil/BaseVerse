package com.arcanihil.baseverse.block.foundation;

import com.arcanihil.baseverse.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Animates cinematic jagged scarlet fracture beams racing from the Destruction block
 * to nearby blocks, cracking them open and shattering even bedrock and barriers.
 */
public class FoundationDestructionBlockEntity extends BlockEntity {
    private static final DustParticleOptions SCARLET_CORE =
            new DustParticleOptions(new Vector3f(1.0F, 0.10F, 0.20F), 1.6F);
    private static final DustColorTransitionOptions SCARLET_CRACK =
            new DustColorTransitionOptions(new Vector3f(1.0F, 0.14F, 0.24F), new Vector3f(0.28F, 0.0F, 0.05F), 1.5F);
    private static final DustColorTransitionOptions SCARLET_SPARK =
            new DustColorTransitionOptions(new Vector3f(1.0F, 0.55F, 0.60F), new Vector3f(0.85F, 0.05F, 0.15F), 1.1F);

    private static final int RADIUS = 100;
    private static final int TRAVEL_TICKS = 14;
    private static final int SEGMENTS = 12;

    private BlockPos currentTarget;
    private int progressTick;
    private final List<Vec3> crackPath = new ArrayList<>();
    private final List<Vec3> branchPath = new ArrayList<>();

    public FoundationDestructionBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FOUNDATION_DESTRUCTION.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FoundationDestructionBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        RandomSource random = serverLevel.random;

        // Pulsing scarlet aura & rising crimson embers around the core
        long time = serverLevel.getGameTime();
        if (time % 2 == 0) {
            double angle = (time * 0.25) % (Math.PI * 2);
            double ox = Math.cos(angle) * 0.72;
            double oz = Math.sin(angle) * 0.72;
            serverLevel.sendParticles(SCARLET_CORE, pos.getX() + 0.5 + ox, pos.getY() + 0.55, pos.getZ() + 0.5 + oz, 1, 0.04, 0.12, 0.04, 0);
            serverLevel.sendParticles(ParticleTypes.CRIMSON_SPORE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 1, 0.6, 0.6, 0.6, 0.02);
        }

        if (be.currentTarget == null || !isDestructible(serverLevel.getBlockState(be.currentTarget))) {
            be.currentTarget = findTarget(serverLevel, pos, random);
            be.progressTick = 0;
            be.crackPath.clear();
            be.branchPath.clear();
            if (be.currentTarget != null) {
                be.buildJaggedPaths(pos, be.currentTarget, random);
                serverLevel.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 0.25F, 1.6F);
            }
            return;
        }

        be.progressTick++;
        double progress = Math.min(1.0, (double) be.progressTick / TRAVEL_TICKS);

        // Render the entire active jagged fracture up to the current progress tip
        int activePoints = Math.max(2, (int) Math.ceil(progress * be.crackPath.size()));
        for (int i = 0; i < activePoints - 1 && i + 1 < be.crackPath.size(); i++) {
            spawnSegmentParticles(serverLevel, be.crackPath.get(i), be.crackPath.get(i + 1), 3, SCARLET_CRACK);
        }

        // Render secondary branching crack once main fracture passes halfway
        if (progress > 0.45 && be.branchPath.size() >= 2) {
            spawnSegmentParticles(serverLevel, be.branchPath.get(0), be.branchPath.get(1), 2, SCARLET_SPARK);
            if (be.branchPath.size() >= 3) {
                spawnSegmentParticles(serverLevel, be.branchPath.get(1), be.branchPath.get(2), 2, SCARLET_SPARK);
            }
        }

        // Target block surface sparks and crack overlay
        int stage = Math.min(9, (int) (progress * 9));
        serverLevel.destroyBlockProgress(pos.hashCode(), be.currentTarget, stage);
        if (progress > 0.5) {
            serverLevel.sendParticles(
                    SCARLET_SPARK,
                    be.currentTarget.getX() + 0.5,
                    be.currentTarget.getY() + 0.5,
                    be.currentTarget.getZ() + 0.5,
                    3, 0.35, 0.35, 0.35, 0.04
            );
        }

        if (be.progressTick >= TRAVEL_TICKS) {
            shatterTarget(serverLevel, pos, be.currentTarget);
            be.currentTarget = null;
            be.progressTick = 0;
            be.crackPath.clear();
            be.branchPath.clear();
        }
    }

    private void buildJaggedPaths(BlockPos from, BlockPos to, RandomSource random) {
        Vec3 start = Vec3.atCenterOf(from);
        Vec3 end = Vec3.atCenterOf(to);
        crackPath.add(start);

        for (int i = 1; i < SEGMENTS; i++) {
            double t = (double) i / SEGMENTS;
            double envelope = Math.sin(t * Math.PI);
            Vec3 base = start.lerp(end, t);
            double jx = (random.nextDouble() - 0.5) * 0.85 * envelope;
            double jy = (random.nextDouble() - 0.5) * 0.55 * envelope;
            double jz = (random.nextDouble() - 0.5) * 0.85 * envelope;
            crackPath.add(base.add(jx, jy, jz));
        }
        crackPath.add(end);

        // Secondary lightning-like side branch from the midpoint
        Vec3 mid = crackPath.get(SEGMENTS / 2);
        Vec3 b1 = mid.add((random.nextDouble() - 0.5) * 0.9, (random.nextDouble() - 0.5) * 0.7, (random.nextDouble() - 0.5) * 0.9);
        Vec3 b2 = b1.add((random.nextDouble() - 0.5) * 0.8, (random.nextDouble() - 0.5) * 0.6, (random.nextDouble() - 0.5) * 0.8);
        branchPath.add(mid);
        branchPath.add(b1);
        branchPath.add(b2);
    }

    private static void spawnSegmentParticles(ServerLevel level, Vec3 a, Vec3 b, int steps, DustColorTransitionOptions particle) {
        int actualSteps = Math.max(steps, Math.min(8, (int) Math.ceil(a.distanceTo(b) * 2.0)));
        for (int s = 0; s <= actualSteps; s++) {
            double t = (double) s / actualSteps;
            Vec3 p = a.lerp(b, t);
            level.sendParticles(particle, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0.0);
        }
    }

    private static void shatterTarget(ServerLevel level, BlockPos origin, BlockPos target) {
        level.destroyBlockProgress(origin.hashCode(), target, -1);
        double cx = target.getX() + 0.5;
        double cy = target.getY() + 0.5;
        double cz = target.getZ() + 0.5;

        // Cinematic scarlet shockwave & burst
        level.sendParticles(SCARLET_CRACK, cx, cy, cz, 18, 0.45, 0.45, 0.45, 0.08);
        level.sendParticles(SCARLET_SPARK, cx, cy, cz, 12, 0.35, 0.35, 0.35, 0.12);
        level.sendParticles(ParticleTypes.CRIT, cx, cy, cz, 10, 0.3, 0.3, 0.3, 0.18);
        level.playSound(null, target, SoundEvents.WITHER_BREAK_BLOCK, SoundSource.BLOCKS, 0.35F, 1.35F);
        level.playSound(null, target, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.BLOCKS, 0.7F, 0.75F);

        level.destroyBlock(target, true);
    }

    private static BlockPos findTarget(ServerLevel level, BlockPos origin, RandomSource random) {
        int maxDistSq = RADIUS * RADIUS;
        for (int attempt = 0; attempt < 64; attempt++) {
            int dx = random.nextIntBetweenInclusive(-RADIUS, RADIUS);
            int dy = random.nextIntBetweenInclusive(-RADIUS, RADIUS);
            int dz = random.nextIntBetweenInclusive(-RADIUS, RADIUS);
            if ((dx == 0 && dy == 0 && dz == 0) || (dx * dx + dy * dy + dz * dz > maxDistSq)) {
                continue;
            }
            BlockPos candidate = origin.offset(dx, dy, dz);
            if (level.isLoaded(candidate) && isDestructible(level.getBlockState(candidate))) {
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
