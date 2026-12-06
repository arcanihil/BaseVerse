package com.arcanihil.baseverse.block.foundation;

import com.arcanihil.baseverse.ModBlocks;
import com.arcanihil.baseverse.foundation.Foundation;
import com.arcanihil.baseverse.foundation.ModDamageTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Supports both standalone Destruction blocks and the 7-block "Ядро Разрушения" multiblock
 * (1 center + 6 adjacent faces). When formed, only the center fires a single massive lightning
 * bolt that shatters 3x3x3 areas and kills nearby non-creative living entities.
 */
public class FoundationDestructionBlockEntity extends BlockEntity {
    public enum CoreRole {
        NONE,
        CENTER,
        SATELLITE
    }

    private static final DustColorTransitionOptions SCARLET_BURST =
            new DustColorTransitionOptions(new Vector3f(1.0F, 0.14F, 0.24F), new Vector3f(0.28F, 0.0F, 0.05F), 1.5F);
    private static final DustColorTransitionOptions SCARLET_SPARK =
            new DustColorTransitionOptions(new Vector3f(1.0F, 0.65F, 0.70F), new Vector3f(0.85F, 0.05F, 0.15F), 1.1F);

    public static final int RADIUS = 100;
    public static final int TRAVEL_TICKS = 12;
    private static final double CORE_KILL_RADIUS = 8.0;

    @Nullable
    private BlockPos currentTarget;
    private long targetStartTime;
    private long boltSeed;
    private int searchRadius = 1;
    private CoreRole coreRole = CoreRole.NONE;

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

    public CoreRole getCoreRole() {
        return coreRole;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FoundationDestructionBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        RandomSource random = serverLevel.random;

        CoreRole detectedRole = detectCoreRole(serverLevel, pos);
        if (detectedRole != be.coreRole) {
            be.coreRole = detectedRole;
            if (detectedRole == CoreRole.SATELLITE) {
                if (be.currentTarget != null) {
                    serverLevel.destroyBlockProgress(pos.hashCode(), be.currentTarget, -1);
                }
                be.currentTarget = null;
            }
            be.syncToClient(serverLevel, pos, state);
        }

        if (be.coreRole == CoreRole.SATELLITE) {
            return;
        }

        if (be.coreRole == CoreRole.CENTER && serverLevel.getGameTime() % 5 == 0) {
            killEntitiesInArea(serverLevel, new AABB(pos).inflate(CORE_KILL_RADIUS));
        }

        if (be.currentTarget == null || !isDestructible(serverLevel.getBlockState(be.currentTarget))) {
            BlockPos next = be.findNearestTarget(serverLevel, pos, random);
            if (next != null) {
                be.currentTarget = next;
                be.targetStartTime = serverLevel.getGameTime();
                be.boltSeed = random.nextLong();
                be.syncToClient(serverLevel, pos, state);
                float pitch = be.coreRole == CoreRole.CENTER ? 1.1F : 1.7F;
                serverLevel.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 0.3F, pitch);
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
            if (be.coreRole == CoreRole.CENTER) {
                shatterArea3x3x3(serverLevel, pos, be.currentTarget);
                killEntitiesInArea(serverLevel, new AABB(be.currentTarget).inflate(3.5));
            } else {
                shatterSingle(serverLevel, pos, be.currentTarget);
            }
            be.currentTarget = null;
            be.syncToClient(serverLevel, pos, state);
        }
    }

    private static CoreRole detectCoreRole(ServerLevel level, BlockPos pos) {
        if (hasAllSixNeighbors(level, pos)) {
            return CoreRole.CENTER;
        }
        for (Direction dir : Direction.values()) {
            BlockPos neighbor = pos.relative(dir);
            if (level.getBlockState(neighbor).is(ModBlocks.FOUNDATION_DESTRUCTION.get())
                    && hasAllSixNeighbors(level, neighbor)) {
                return CoreRole.SATELLITE;
            }
        }
        return CoreRole.NONE;
    }

    private static boolean hasAllSixNeighbors(ServerLevel level, BlockPos pos) {
        for (Direction dir : Direction.values()) {
            if (!level.getBlockState(pos.relative(dir)).is(ModBlocks.FOUNDATION_DESTRUCTION.get())) {
                return false;
            }
        }
        return true;
    }

    private static void killEntitiesInArea(ServerLevel level, AABB box) {
        List<LivingEntity> entities = level.getEntitiesOfClass(LivingEntity.class, box,
                living -> living.isAlive() && !(living instanceof Player p && (p.isCreative() || p.isSpectator())));
        for (LivingEntity living : entities) {
            living.hurt(ModDamageTypes.of(level, Foundation.DESTRUCTION), Float.MAX_VALUE);
        }
    }

    private void syncToClient(ServerLevel level, BlockPos pos, BlockState state) {
        setChanged();
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
    }

    @Nullable
    private BlockPos findNearestTarget(ServerLevel level, BlockPos origin, RandomSource random) {
        // Exact shell scan up to r = 14 so no nearby blocks are ever skipped
        int exactLimit = Math.min(14, RADIUS);
        for (int r = 1; r <= exactLimit; r++) {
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
                searchRadius = exactLimit + 1;
                return matches.get(random.nextInt(matches.size()));
            }
        }

        // Spherical shell sampling from r = 15..RADIUS
        int startR = Math.max(exactLimit + 1, searchRadius);
        for (int r = startR; r <= RADIUS; r++) {
            for (int attempt = 0; attempt < 64; attempt++) {
                double theta = random.nextDouble() * Math.PI * 2.0;
                double phi = Math.acos(2.0 * random.nextDouble() - 1.0);
                int dx = (int) Math.round(r * Math.sin(phi) * Math.cos(theta));
                int dy = (int) Math.round(r * Math.cos(phi));
                int dz = (int) Math.round(r * Math.sin(phi) * Math.sin(theta));
                if (dx == 0 && dy == 0 && dz == 0) {
                    continue;
                }
                BlockPos candidate = origin.offset(dx, dy, dz);
                if (level.isLoaded(candidate) && isDestructible(level.getBlockState(candidate))) {
                    searchRadius = r;
                    return candidate;
                }
            }
        }
        searchRadius = exactLimit + 1;
        return null;
    }

    private static void shatterSingle(ServerLevel level, BlockPos origin, BlockPos target) {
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

    private static void shatterArea3x3x3(ServerLevel level, BlockPos origin, BlockPos centerTarget) {
        level.destroyBlockProgress(origin.hashCode(), centerTarget, -1);
        double cx = centerTarget.getX() + 0.5;
        double cy = centerTarget.getY() + 0.5;
        double cz = centerTarget.getZ() + 0.5;

        level.sendParticles(SCARLET_BURST, cx, cy, cz, 45, 1.1, 1.1, 1.1, 0.16);
        level.sendParticles(SCARLET_SPARK, cx, cy, cz, 28, 0.9, 0.9, 0.9, 0.20);
        level.sendParticles(ParticleTypes.CRIT, cx, cy, cz, 24, 0.8, 0.8, 0.8, 0.25);
        level.playSound(null, centerTarget, SoundEvents.WITHER_BREAK_BLOCK, SoundSource.BLOCKS, 0.55F, 0.95F);
        level.playSound(null, centerTarget, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.BLOCKS, 0.9F, 0.6F);

        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos p = centerTarget.offset(dx, dy, dz);
                    if (level.isLoaded(p) && isDestructible(level.getBlockState(p))) {
                        level.destroyBlock(p, true);
                    }
                }
            }
        }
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
        tag.putInt("CoreRole", coreRole.ordinal());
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
        int roleIdx = tag.getInt("CoreRole");
        CoreRole[] roles = CoreRole.values();
        coreRole = (roleIdx >= 0 && roleIdx < roles.length) ? roles[roleIdx] : CoreRole.NONE;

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
