package com.arcanihil.baseverse.block.foundation;

import com.arcanihil.baseverse.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Targets the closest destructible blocks first (expanding outward up to 100 blocks),
 * syncs the active target to clients for custom 3D scarlet lightning rendering,
 * and shatters blocks including bedrock and barriers (excluding Imperianite and Foundations).
 */
public class FoundationDestructionBlockEntity extends BlockEntity {
    private static final DustColorTransitionOptions SCARLET_BURST =
            new DustColorTransitionOptions(new Vector3f(1.0F, 0.14F, 0.24F), new Vector3f(0.28F, 0.0F, 0.05F), 1.5F);
    private static final DustColorTransitionOptions SCARLET_SPARK =
            new DustColorTransitionOptions(new Vector3f(1.0F, 0.65F, 0.70F), new Vector3f(0.85F, 0.05F, 0.15F), 1.1F);

    public static final int RADIUS = 100;
    public static final int TRAVEL_TICKS = 12;

    @Nullable
    private BlockPos currentTarget;
    private long targetStartTime;
    private long boltSeed;
    private int searchRadius = 1;

    public FoundationDestructionBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FOUNDATION_DESTRUCTION.get(), pos, state);
    }

    @Nullable
    public BlockPos getCurrentTarget() {
        return currentTarget;
    }

    public long getTargetStartTime() {
        return targetStartTime;
    }

    public long getBoltSeed() {
        return boltSeed;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FoundationDestructionBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        RandomSource random = serverLevel.random;

        if (be.currentTarget == null || !isDestructible(serverLevel.getBlockState(be.currentTarget))) {
            BlockPos next = be.findNearestTarget(serverLevel, pos, random);
            if (next != null) {
                be.currentTarget = next;
                be.targetStartTime = serverLevel.getGameTime();
                be.boltSeed = random.nextLong();
                be.syncToClient(serverLevel, pos, state);
                serverLevel.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 0.25F, 1.7F);
            } else if (be.currentTarget != null) {
                be.currentTarget = null;
                be.syncToClient(serverLevel, pos, state);
            }
            return;
        }

        long elapsed = serverLevel.getGameTime() - be.targetStartTime;
        double progress = Math.min(1.0, (double) elapsed / TRAVEL_TICKS);

        int stage = Math.min(9, (int) (progress * 9));
        serverLevel.destroyBlockProgress(pos.hashCode(), be.currentTarget, stage);

        if (elapsed >= TRAVEL_TICKS) {
            shatterTarget(serverLevel, pos, be.currentTarget);
            be.currentTarget = null;
            be.syncToClient(serverLevel, pos, state);
        }
    }

    private void syncToClient(ServerLevel level, BlockPos pos, BlockState state) {
        setChanged();
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
    }

    @Nullable
    private BlockPos findNearestTarget(ServerLevel level, BlockPos origin, RandomSource random) {
        // Check from r = 1 outward so closest blocks are always destroyed first
        for (int r = 1; r <= RADIUS; r++) {
            if (r <= 6) {
                List<BlockPos> matches = new ArrayList<>();
                int rSq = r * r;
                int prevSq = (r - 1) * (r - 1);
                for (int dx = -r; dx <= r; dx++) {
                    for (int dy = -r; dy <= r; dy++) {
                        for (int dz = -r; dz <= r; dz++) {
                            int distSq = dx * dx + dy * dy + dz * dz;
                            if (distSq > rSq || distSq <= prevSq) {
                                continue;
                            }
                            BlockPos candidate = origin.offset(dx, dy, dz);
                            if (level.isLoaded(candidate) && isDestructible(level.getBlockState(candidate))) {
                                matches.add(candidate);
                            }
                        }
                    }
                }
                if (!matches.isEmpty()) {
                    searchRadius = r;
                    return matches.get(random.nextInt(matches.size()));
                }
            } else {
                // For larger shells, start from the last known active radius and sample densely
                int effectiveR = Math.max(r, searchRadius);
                if (effectiveR > RADIUS) {
                    searchRadius = 1;
                    return null;
                }
                for (int attempt = 0; attempt < 48; attempt++) {
                    double theta = random.nextDouble() * Math.PI * 2.0;
                    double phi = Math.acos(2.0 * random.nextDouble() - 1.0);
                    int dx = (int) Math.round(effectiveR * Math.sin(phi) * Math.cos(theta));
                    int dy = (int) Math.round(effectiveR * Math.cos(phi));
                    int dz = (int) Math.round(effectiveR * Math.sin(phi) * Math.sin(theta));
                    if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                    }
                    BlockPos candidate = origin.offset(dx, dy, dz);
                    if (level.isLoaded(candidate) && isDestructible(level.getBlockState(candidate))) {
                        searchRadius = effectiveR;
                        return candidate;
                    }
                }
                searchRadius = effectiveR + 1;
            }
        }
        searchRadius = 1;
        return null;
    }

    private static void shatterTarget(ServerLevel level, BlockPos origin, BlockPos target) {
        level.destroyBlockProgress(origin.hashCode(), target, -1);
        double cx = target.getX() + 0.5;
        double cy = target.getY() + 0.5;
        double cz = target.getZ() + 0.5;

        level.sendParticles(SCARLET_BURST, cx, cy, cz, 20, 0.45, 0.45, 0.45, 0.10);
        level.sendParticles(SCARLET_SPARK, cx, cy, cz, 14, 0.35, 0.35, 0.35, 0.14);
        level.sendParticles(ParticleTypes.CRIT, cx, cy, cz, 12, 0.3, 0.3, 0.3, 0.20);
        level.playSound(null, target, SoundEvents.WITHER_BREAK_BLOCK, SoundSource.BLOCKS, 0.30F, 1.4F);
        level.playSound(null, target, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.BLOCKS, 0.7F, 0.75F);

        level.destroyBlock(target, true);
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

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (currentTarget != null) {
            tag.putInt("TargetX", currentTarget.getX());
            tag.putInt("TargetY", currentTarget.getY());
            tag.putInt("TargetZ", currentTarget.getZ());
            tag.putLong("TargetStart", targetStartTime);
            tag.putLong("BoltSeed", boltSeed);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("TargetX")) {
            currentTarget = new BlockPos(tag.getInt("TargetX"), tag.getInt("TargetY"), tag.getInt("TargetZ"));
            targetStartTime = tag.getLong("TargetStart");
            boltSeed = tag.getLong("BoltSeed");
        } else {
            currentTarget = null;
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
