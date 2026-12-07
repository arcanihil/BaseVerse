package com.arcanihil.baseverse.magic.high;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.ModBlocks;
import com.arcanihil.baseverse.ModItems;
import com.arcanihil.baseverse.network.HighMagicPayloads.HighMagicCastPayload;
import com.arcanihil.baseverse.network.HighMagicPayloads.HighMagicImpactPayload;
import com.arcanihil.baseverse.network.HighMagicPayloads.HighMagicLaunchPayload;
import com.arcanihil.baseverse.path.ModAttachments;
import com.arcanihil.baseverse.path.StudyPath;
import com.arcanihil.baseverse.stats.LifeStatsData;
import com.arcanihil.baseverse.stats.LifeStatsManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ConcretePowderBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Handles Verbal High Magic incantations spoken in chat ("шар воды", "шар огня", "шар земли"),
 * launches the summoned elemental orb/dirt cube toward the caster's aim, damages targets, and interacts with blocks.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID)
public class HighMagicManager {
    public enum OrbElement {
        WATER(new DustParticleOptions(new Vector3f(0.10F, 0.65F, 0.98F), 1.4F), ParticleTypes.SPLASH),
        FIRE(new DustParticleOptions(new Vector3f(0.98F, 0.42F, 0.08F), 1.4F), ParticleTypes.FLAME),
        EARTH(new DustParticleOptions(new Vector3f(0.52F, 0.36F, 0.20F), 1.4F),
                new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DIRT.defaultBlockState())),
        ICE(new DustParticleOptions(new Vector3f(0.65F, 0.92F, 1.00F), 1.4F), ParticleTypes.SNOWFLAKE),
        AIR(new DustParticleOptions(new Vector3f(0.88F, 0.96F, 1.00F), 1.3F), ParticleTypes.CLOUD);

        public final DustParticleOptions dust;
        public final ParticleOptions ambient;

        OrbElement(DustParticleOptions dust, ParticleOptions ambient) {
            this.dust = dust;
            this.ambient = ambient;
        }
    }

    private static class ActiveOrbCast {
        final int castId;
        final ServerLevel level;
        final UUID casterId;
        final OrbElement element;
        Vec3 pos;
        Vec3 velocity = Vec3.ZERO;
        final int castTicks;
        final int totalTicks;
        int age = 0;
        boolean launched = false;

        ActiveOrbCast(int castId, ServerLevel level, UUID casterId, OrbElement element, Vec3 pos, int castTicks, int totalTicks) {
            this.castId = castId;
            this.level = level;
            this.casterId = casterId;
            this.element = element;
            this.pos = pos;
            this.castTicks = castTicks;
            this.totalTicks = totalTicks;
        }
    }

    private static final AtomicInteger NEXT_CAST_ID = new AtomicInteger(1);
    private static final List<ActiveOrbCast> ACTIVE_CASTS = new ArrayList<>();

    @SubscribeEvent
    public static void onServerChat(ServerChatEvent event) {
        ServerPlayer player = event.getPlayer();
        String msg = event.getRawText().trim().toLowerCase(Locale.ROOT);
        if (msg.contains("магический круг явись") || msg.contains("magic circle appear")) {
            trySummonMagicCircle(player);
            return;
        }
        OrbElement element = parseElement(msg);
        if (element == null) {
            return;
        }

        LifeStatsData stats = player.getData(ModAttachments.LIFE_STATS.get());
        StudyPath path = player.getData(ModAttachments.STUDY_PATH.get());
        if (path != StudyPath.MAGICAL || !stats.magic().unlocked()) {
            player.displayClientMessage(Component.translatable("message.baseverse.high_magic_need_awakened"), true);
            return;
        }
        if (stats.tree().magicNodeRank("ms_high_low_verbal") <= 0) {
            player.displayClientMessage(Component.translatable("message.baseverse.high_magic_need_verbal_low"), true);
            return;
        }
        if (!hasHighCatalyst(player)) {
            player.displayClientMessage(Component.translatable("message.baseverse.high_magic_need_catalyst"), true);
            return;
        }
        if (stats.magic().exhausted()) {
            player.displayClientMessage(Component.translatable("message.baseverse.magic_exhausted_locked"), true);
            return;
        }

        float cost = 18.0F * stats.tree().schoolExhaustionFactor("high");
        LifeStatsData.AspectStat updatedMagic = stats.magic()
                .addXp(15)
                .addExhaustion(cost, stats.magicMaxExhaustion());
        LifeStatsManager.sync(player, stats.withMagic(updatedMagic));
        if (updatedMagic.exhausted()) {
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0, true, false));
            player.displayClientMessage(Component.translatable("message.baseverse.magic_exhausted_triggered"), true);
        }

        int castId = NEXT_CAST_ID.getAndIncrement();
        Vec3 orbPos = player.getEyePosition().add(player.getLookAngle().scale(2.0));
        int castTicks = 22;
        int totalTicks = 110;

        ACTIVE_CASTS.add(new ActiveOrbCast(castId, player.serverLevel(), player.getUUID(), element, orbPos, castTicks, totalTicks));
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new HighMagicCastPayload(
                castId,
                player.getId(),
                element.ordinal(),
                orbPos.x,
                orbPos.y,
                orbPos.z,
                castTicks,
                totalTicks
        ));
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (ACTIVE_CASTS.isEmpty()) {
            return;
        }

        Iterator<ActiveOrbCast> it = ACTIVE_CASTS.iterator();
        while (it.hasNext()) {
            ActiveOrbCast cast = it.next();
            int t = cast.age++;
            ServerPlayer caster = cast.level.getServer().getPlayerList().getPlayer(cast.casterId);

            if (t < cast.castTicks) {
                double progress = t / (double) cast.castTicks;
                double radius = 1.5 * (1.0 - progress) + 0.15;
                for (int k = 0; k < 3; k++) {
                    double angle = t * 0.45 + k * (Math.PI * 2.0 / 3.0);
                    double px = cast.pos.x + Math.cos(angle) * radius;
                    double py = cast.pos.y + Math.sin(t * 0.35 + k) * 0.32 * (1.0 - progress);
                    double pz = cast.pos.z + Math.sin(angle) * radius;
                    cast.level.sendParticles(cast.element.dust, px, py, pz, 1, 0.02, 0.02, 0.02, 0.0);
                }
                if (t % 2 == 0) {
                    cast.level.sendParticles(ParticleTypes.END_ROD, cast.pos.x, cast.pos.y, cast.pos.z, 1, 0.22, 0.22, 0.22, 0.02);
                }
                if (t == 0 || t == 7 || t == 14) {
                    cast.level.playSound(null, cast.pos.x, cast.pos.y, cast.pos.z,
                            SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 0.85F + (float) progress * 0.65F);
                }
                continue;
            }

            if (!cast.launched) {
                cast.launched = true;
                Vec3 dir = caster != null ? caster.getLookAngle() : new Vec3(0, 0, 1);
                if (caster != null) {
                    cast.pos = caster.getEyePosition().add(dir.scale(1.6));
                }
                cast.velocity = dir.normalize().scale(0.90);

                cast.level.sendParticles(ParticleTypes.FLASH, cast.pos.x, cast.pos.y, cast.pos.z, 1, 0, 0, 0, 0);
                cast.level.playSound(null, cast.pos.x, cast.pos.y, cast.pos.z,
                        SoundEvents.WIND_CHARGE_THROW, SoundSource.PLAYERS, 1.0F, 0.9F);

                if (caster != null) {
                    PacketDistributor.sendToPlayersTrackingEntityAndSelf(caster, new HighMagicLaunchPayload(
                            cast.castId, cast.pos.x, cast.pos.y, cast.pos.z,
                            cast.velocity.x, cast.velocity.y, cast.velocity.z
                    ));
                }
            }

            // Projectile flight & collision check
            Vec3 nextPos = cast.pos.add(cast.velocity);
            LivingEntity hitEntity = findHitEntity(cast, caster, nextPos);
            if (hitEntity != null) {
                onEntityImpact(cast, caster, hitEntity);
                sendImpact(cast, caster);
                it.remove();
                continue;
            }

            BlockHitResult blockHit = cast.level.clip(new ClipContext(
                    cast.pos, nextPos, ClipContext.Block.COLLIDER,
                    cast.element == OrbElement.FIRE ? ClipContext.Fluid.ANY : ClipContext.Fluid.NONE,
                    caster != null ? caster : null
            ));
            if (blockHit.getType() == HitResult.Type.BLOCK) {
                onBlockImpact(cast, caster, blockHit);
                sendImpact(cast, caster);
                it.remove();
                continue;
            }

            cast.pos = nextPos;
            cast.level.sendParticles(cast.element.ambient, cast.pos.x, cast.pos.y, cast.pos.z, 2, 0.12, 0.12, 0.12, 0.02);
            cast.level.sendParticles(cast.element.dust, cast.pos.x, cast.pos.y, cast.pos.z, 2, 0.10, 0.10, 0.10, 0.0);

            if (cast.age >= cast.totalTicks) {
                sendImpact(cast, caster);
                it.remove();
            }
        }
    }

    private static LivingEntity findHitEntity(ActiveOrbCast cast, ServerPlayer caster, Vec3 nextPos) {
        AABB searchBox = new AABB(cast.pos, nextPos).inflate(0.65);
        LivingEntity closest = null;
        double closestDist = Double.MAX_VALUE;
        for (Entity entity : cast.level.getEntities(caster, searchBox, e -> e instanceof LivingEntity && e.isAlive())) {
            AABB entityBox = entity.getBoundingBox().inflate(0.35);
            Optional<Vec3> hit = entityBox.clip(cast.pos, nextPos);
            if (hit.isPresent() || entityBox.contains(cast.pos)) {
                double dist = cast.pos.distanceToSqr(entity.position());
                if (dist < closestDist) {
                    closestDist = dist;
                    closest = (LivingEntity) entity;
                }
            }
        }
        return closest;
    }

    private static void onEntityImpact(ActiveOrbCast cast, ServerPlayer caster, LivingEntity target) {
        var source = caster != null ? caster.damageSources().indirectMagic(caster, caster) : cast.level.damageSources().magic();
        Vec3 kb = new Vec3(cast.velocity.x, 0.25, cast.velocity.z).normalize();

        switch (cast.element) {
            case WATER -> {
                target.hurt(source, 5.0F);
                target.clearFire();
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0));
                target.push(kb.x * 0.55, 0.22, kb.z * 0.55);
                cast.level.playSound(null, target.getX(), target.getY(), target.getZ(),
                        SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 1.0F, 1.1F);
            }
            case FIRE -> {
                target.hurt(source, 6.0F);
                target.igniteForSeconds(5);
                target.push(kb.x * 0.45, 0.20, kb.z * 0.45);
                cast.level.playSound(null, target.getX(), target.getY(), target.getZ(),
                        SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
            }
            case EARTH -> {
                target.hurt(source, 8.0F);
                target.push(kb.x * 0.95, 0.35, kb.z * 0.95);
                cast.level.playSound(null, target.getX(), target.getY(), target.getZ(),
                        SoundEvents.GRAVEL_BREAK, SoundSource.PLAYERS, 1.1F, 0.8F);
            }
            case ICE -> {
                target.hurt(source, 5.5F);
                target.setTicksFrozen(Math.max(target.getTicksFrozen(), 160));
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
                target.push(kb.x * 0.50, 0.20, kb.z * 0.50);
                cast.level.playSound(null, target.getX(), target.getY(), target.getZ(),
                        SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.9F, 1.4F);
            }
            case AIR -> {
                target.hurt(source, 4.0F);
                target.push(kb.x * 1.50, 0.50, kb.z * 1.50);
                pushNearbyAir(cast, caster, target.position());
                cast.level.playSound(null, target.getX(), target.getY(), target.getZ(),
                        SoundEvents.WIND_CHARGE_THROW, SoundSource.PLAYERS, 1.1F, 1.2F);
            }
        }
        spawnImpactBurst(cast, target.position().add(0, target.getBbHeight() * 0.5, 0));
    }

    private static void onBlockImpact(ActiveOrbCast cast, ServerPlayer caster, BlockHitResult hit) {
        BlockPos hitPos = hit.getBlockPos();
        Direction face = hit.getDirection();
        BlockPos placePos = hitPos.relative(face);
        BlockState hitState = cast.level.getBlockState(hitPos);

        switch (cast.element) {
            case FIRE -> {
                // Ignite TNT, unlit campfires, melt ice/snow, or place fire
                if (hitState.is(Blocks.TNT)) {
                    cast.level.removeBlock(hitPos, false);
                    PrimedTnt tnt = new PrimedTnt(cast.level, hitPos.getX() + 0.5, hitPos.getY(), hitPos.getZ() + 0.5, caster);
                    cast.level.addFreshEntity(tnt);
                    cast.level.playSound(null, hitPos, SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 1.0F, 1.0F);
                } else if (hitState.getBlock() instanceof CampfireBlock && !hitState.getValue(CampfireBlock.LIT)) {
                    cast.level.setBlock(hitPos, hitState.setValue(CampfireBlock.LIT, true), 3);
                } else if (hitState.is(Blocks.ICE) || hitState.is(Blocks.FROSTED_ICE)) {
                    cast.level.setBlock(hitPos, Blocks.WATER.defaultBlockState(), 3);
                } else if (hitState.is(Blocks.SNOW) || hitState.is(Blocks.SNOW_BLOCK)) {
                    cast.level.removeBlock(hitPos, false);
                } else if (hitState.getFluidState().is(Fluids.WATER) || hitState.getFluidState().is(Fluids.FLOWING_WATER)) {
                    cast.level.playSound(null, hitPos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.9F, 1.2F);
                    cast.level.sendParticles(ParticleTypes.CLOUD, hitPos.getX() + 0.5, hitPos.getY() + 1.0, hitPos.getZ() + 0.5, 10, 0.3, 0.2, 0.3, 0.04);
                } else if (BaseFireBlock.canBePlacedAt(cast.level, placePos, face)) {
                    cast.level.setBlock(placePos, BaseFireBlock.getState(cast.level, placePos), 11);
                }
                cast.level.playSound(null, hitPos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.9F, 1.0F);
            }
            case WATER -> {
                // Extinguish fire, cool lava, hydrate farmland, convert dirt -> mud
                for (BlockPos p : BlockPos.betweenClosed(hitPos.offset(-2, -2, -2), hitPos.offset(2, 2, 2))) {
                    BlockState s = cast.level.getBlockState(p);
                    if (s.is(BlockTags.FIRE)) {
                        cast.level.removeBlock(p, false);
                        cast.level.playSound(null, p, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7F, 1.2F);
                    } else if (s.getBlock() instanceof CampfireBlock && s.getValue(CampfireBlock.LIT)) {
                        cast.level.setBlock(p, s.setValue(CampfireBlock.LIT, false), 3);
                    } else if (s.is(Blocks.LAVA)) {
                        boolean source = s.getFluidState().isSource();
                        cast.level.setBlock(p, (source ? Blocks.OBSIDIAN : Blocks.COBBLESTONE).defaultBlockState(), 3);
                        cast.level.playSound(null, p, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.7F, 1.0F);
                    } else if (s.getBlock() instanceof FarmBlock && s.getValue(FarmBlock.MOISTURE) < 7) {
                        cast.level.setBlock(p, s.setValue(FarmBlock.MOISTURE, 7), 2);
                    }
                }
                if (hitState.is(Blocks.DIRT)) {
                    cast.level.setBlock(hitPos, Blocks.MUD.defaultBlockState(), 3);
                } else if (hitState.getBlock() instanceof ConcretePowderBlock) {
                    cast.level.levelEvent(2001, hitPos, net.minecraft.world.level.block.Block.getId(hitState));
                }
                cast.level.playSound(null, hitPos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.9F, 1.1F);
            }
            case EARTH -> {
                // Shatter fragile blocks, crack stone, or place dirt on impact
                if (hitState.is(Blocks.GLASS) || hitState.is(Blocks.GLASS_PANE) || hitState.is(Blocks.ICE)
                        || hitState.is(BlockTags.LEAVES) || hitState.is(BlockTags.FLOWERS)) {
                    cast.level.destroyBlock(hitPos, true, caster);
                } else if (hitState.is(Blocks.STONE)) {
                    cast.level.setBlock(hitPos, Blocks.COBBLESTONE.defaultBlockState(), 3);
                } else if (hitState.is(Blocks.GRASS_BLOCK)) {
                    cast.level.setBlock(hitPos, Blocks.DIRT.defaultBlockState(), 3);
                } else if (cast.level.getBlockState(placePos).canBeReplaced()) {
                    cast.level.setBlock(placePos, Blocks.DIRT.defaultBlockState(), 3);
                }
                cast.level.playSound(null, hitPos, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 1.0F, 0.8F);
            }
            case ICE -> {
                for (BlockPos p : BlockPos.betweenClosed(hitPos.offset(-2, -2, -2), hitPos.offset(2, 2, 2))) {
                    BlockState s = cast.level.getBlockState(p);
                    if (s.is(BlockTags.FIRE)) {
                        cast.level.removeBlock(p, false);
                    } else if (s.is(Blocks.WATER) && s.getFluidState().isSource()) {
                        cast.level.setBlock(p, Blocks.ICE.defaultBlockState(), 3);
                    } else if (s.is(Blocks.LAVA)) {
                        cast.level.setBlock(p, (s.getFluidState().isSource() ? Blocks.OBSIDIAN : Blocks.COBBLESTONE).defaultBlockState(), 3);
                    }
                }
                if (cast.level.getBlockState(placePos).canBeReplaced() && Blocks.SNOW.defaultBlockState().canSurvive(cast.level, placePos)) {
                    cast.level.setBlock(placePos, Blocks.SNOW.defaultBlockState(), 3);
                }
                cast.level.playSound(null, hitPos, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 0.9F, 1.35F);
            }
            case AIR -> {
                pushNearbyAir(cast, caster, hit.getLocation());
                for (BlockPos p : BlockPos.betweenClosed(hitPos.offset(-1, -1, -1), hitPos.offset(1, 1, 1))) {
                    BlockState s = cast.level.getBlockState(p);
                    if (s.is(BlockTags.FIRE)) {
                        cast.level.removeBlock(p, false);
                    } else if (s.is(BlockTags.FLOWERS) || s.is(BlockTags.LEAVES)) {
                        cast.level.destroyBlock(p, true, caster);
                    }
                }
                cast.level.playSound(null, hitPos, SoundEvents.WIND_CHARGE_THROW, SoundSource.BLOCKS, 1.0F, 1.15F);
            }
        }
        spawnImpactBurst(cast, hit.getLocation());
    }

    private static void spawnImpactBurst(ActiveOrbCast cast, Vec3 at) {
        cast.level.sendParticles(cast.element.ambient, at.x, at.y, at.z, 24, 0.4, 0.4, 0.4, 0.12);
        cast.level.sendParticles(cast.element.dust, at.x, at.y, at.z, 20, 0.35, 0.35, 0.35, 0.10);
    }

    private static void sendImpact(ActiveOrbCast cast, ServerPlayer caster) {
        if (caster != null) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(caster, new HighMagicImpactPayload(cast.castId));
        }
    }

    private static void pushNearbyAir(ActiveOrbCast cast, ServerPlayer caster, Vec3 center) {
        AABB box = new AABB(center.x - 2.6, center.y - 2.6, center.z - 2.6, center.x + 2.6, center.y + 2.6, center.z + 2.6);
        for (Entity e : cast.level.getEntities(caster, box, ent -> ent instanceof LivingEntity && ent.isAlive())) {
            Vec3 diff = e.position().subtract(center);
            Vec3 horiz = new Vec3(diff.x, 0.0, diff.z);
            Vec3 push = horiz.lengthSqr() > 1.0E-4 ? horiz.normalize().scale(1.1) : new Vec3(0, 0, 1.1);
            e.push(push.x, 0.42, push.z);
        }
    }

    private static void trySummonMagicCircle(ServerPlayer player) {
        LifeStatsData stats = player.getData(ModAttachments.LIFE_STATS.get());
        StudyPath path = player.getData(ModAttachments.STUDY_PATH.get());
        if (path != StudyPath.MAGICAL || !stats.magic().unlocked()) {
            player.displayClientMessage(Component.translatable("message.baseverse.high_magic_need_awakened"), true);
            return;
        }
        if (!hasHighCatalyst(player)) {
            player.displayClientMessage(Component.translatable("message.baseverse.high_magic_need_catalyst"), true);
            return;
        }
        if (stats.magic().exhausted()) {
            player.displayClientMessage(Component.translatable("message.baseverse.magic_exhausted_locked"), true);
            return;
        }

        ServerLevel level = player.serverLevel();
        BlockPos centerFloor = player.blockPosition().below();
        int matchedTier = 0;
        for (int tier = 4; tier >= 1; tier--) {
            if (isQuartzSquare(level, centerFloor, tier)) {
                matchedTier = tier;
                break;
            }
        }
        if (matchedTier == 0) {
            player.displayClientMessage(Component.translatable("message.baseverse.circle_need_quartz"), true);
            return;
        }

        String perkKey = switch (matchedTier) {
            case 1 -> "ms_high_low_circles";
            case 2 -> "ms_high_scholar_circles";
            case 3 -> "ms_high_core_circles";
            default -> "ms_high_extreme_circles";
        };
        if (stats.tree().magicNodeRank(perkKey) <= 0) {
            player.displayClientMessage(Component.translatable("message.baseverse.circle_need_tier_perk", matchedTier), true);
            return;
        }

        BlockPos circlePos = player.blockPosition();
        if (!level.getBlockState(circlePos).canBeReplaced()) {
            return;
        }

        // Consume quartz blocks in the NxN square
        for (int dx = -matchedTier; dx <= matchedTier; dx++) {
            for (int dz = -matchedTier; dz <= matchedTier; dz++) {
                BlockPos p = centerFloor.offset(dx, 0, dz);
                if (level.getBlockState(p).is(Blocks.QUARTZ_BLOCK)) {
                    level.removeBlock(p, false);
                }
            }
        }

        level.setBlock(circlePos, ModBlocks.HIGH_MAGIC_CIRCLE.get().defaultBlockState(), 3);
        if (level.getBlockEntity(circlePos) instanceof HighMagicCircleBlockEntity be) {
            be.initialize(matchedTier, player.getGameProfile().getName());
        }

        level.sendParticles(ParticleTypes.FLASH, circlePos.getX() + 0.5, circlePos.getY() + 0.2, circlePos.getZ() + 0.5, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.END_ROD, circlePos.getX() + 0.5, circlePos.getY() + 0.3, circlePos.getZ() + 0.5, 36, matchedTier * 0.5, 0.25, matchedTier * 0.5, 0.05);
        level.playSound(null, circlePos, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.2F);
    }

    private static boolean isQuartzSquare(ServerLevel level, BlockPos center, int radius) {
        boolean allFilled = true;
        boolean borderOnly = true;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                boolean isQuartz = level.getBlockState(center.offset(dx, 0, dz)).is(Blocks.QUARTZ_BLOCK);
                if (!isQuartz) {
                    allFilled = false;
                }
                if ((Math.abs(dx) == radius || Math.abs(dz) == radius) && !isQuartz) {
                    borderOnly = false;
                }
            }
        }
        return allFilled || borderOnly;
    }

    private static OrbElement parseElement(String msg) {
        if (msg.contains("шар воды") || msg.contains("water orb") || msg.contains("water sphere")) {
            return OrbElement.WATER;
        }
        if (msg.contains("шар огня") || msg.contains("fire orb") || msg.contains("fire sphere")) {
            return OrbElement.FIRE;
        }
        if (msg.contains("шар земли") || msg.contains("earth orb") || msg.contains("earth sphere")) {
            return OrbElement.EARTH;
        }
        if (msg.contains("шар льда") || msg.contains("ice orb") || msg.contains("ice sphere")) {
            return OrbElement.ICE;
        }
        if (msg.contains("шар воздуха") || msg.contains("air orb") || msg.contains("air sphere")) {
            return OrbElement.AIR;
        }
        return null;
    }

    private static boolean hasHighCatalyst(ServerPlayer player) {
        if (player.getMainHandItem().is(ModItems.CATALYST_HIGH.get())
                || player.getOffhandItem().is(ModItems.CATALYST_HIGH.get())) {
            return true;
        }
        return CuriosApi.getCuriosInventory(player)
                .map(inv -> inv.findFirstCurio(ModItems.CATALYST_HIGH.get()).isPresent())
                .orElse(false);
    }
}
