package com.arcanihil.baseverse.foundation;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.ModBlocks;
import com.arcanihil.baseverse.ModItems;
import com.arcanihil.baseverse.block.foundation.FoundationCreationBlock;
import com.arcanihil.baseverse.network.CursePayloads.CurseSyncPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Manages lethal Foundation curses when a Survival/Adventure player holds a Foundation block in their inventory.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID)
public class FoundationCurseManager {
    private static final DustColorTransitionOptions SCARLET_CRUMB =
            new DustColorTransitionOptions(new Vector3f(1.0F, 0.14F, 0.24F), new Vector3f(0.28F, 0.0F, 0.05F), 1.4F);
    private static final DustColorTransitionOptions EMERALD_LIGHT =
            new DustColorTransitionOptions(new Vector3f(0.18F, 0.80F, 0.44F), new Vector3f(0.71F, 0.99F, 0.82F), 1.3F);
    private static final DustColorTransitionOptions MAXIMUM_AURA =
            new DustColorTransitionOptions(new Vector3f(0.04F, 0.48F, 0.24F), new Vector3f(0.25F, 0.85F, 0.50F), 1.6F);
    private static final DustColorTransitionOptions CREATION_CRYSTAL =
            new DustColorTransitionOptions(new Vector3f(1.0F, 1.0F, 1.0F), new Vector3f(0.80F, 0.88F, 0.96F), 1.4F);
    private static final DustColorTransitionOptions SIN_ABYSS =
            new DustColorTransitionOptions(new Vector3f(0.08F, 0.08F, 0.12F), new Vector3f(0.32F, 0.14F, 0.48F), 1.5F);
    private static final DustColorTransitionOptions SYMMETRY_SHARD =
            new DustColorTransitionOptions(new Vector3f(0.78F, 0.62F, 1.0F), new Vector3f(1.0F, 1.0F, 1.0F), 1.3F);
    private static final DustColorTransitionOptions HOLINESS_GOLD =
            new DustColorTransitionOptions(new Vector3f(1.0F, 0.74F, 0.18F), new Vector3f(1.0F, 0.96F, 0.69F), 1.4F);
    private static final DustColorTransitionOptions NOTHINGNESS_VOID =
            new DustColorTransitionOptions(new Vector3f(0.36F, 0.90F, 0.80F), new Vector3f(0.02F, 0.04F, 0.06F), 1.5F);
    private static final DustColorTransitionOptions PRIMORDIAL_OOZE_DUST =
            new DustColorTransitionOptions(new Vector3f(0.48F, 0.16F, 0.72F), new Vector3f(0.10F, 0.03F, 0.15F), 1.6F);

    private static final class ActiveCurse {
        final Foundation foundation;
        int tick;
        final int duration;

        ActiveCurse(Foundation foundation, int duration) {
            this.foundation = foundation;
            this.duration = duration;
        }
    }

    private static final Map<UUID, ActiveCurse> ACTIVE_CURSES = new HashMap<>();

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        UUID uuid = player.getUUID();

        if (player.isCreative() || player.isSpectator() || !player.isAlive()) {
            clearCurse(player);
            return;
        }

        ActiveCurse curse = ACTIVE_CURSES.get(uuid);
        if (curse == null) {
            Foundation found = findImplementedFoundationInInventory(player);
            if (found != null) {
                curse = new ActiveCurse(found, getDurationFor(found));
                ACTIVE_CURSES.put(uuid, curse);
                sync(player, curse);
            }
            return;
        }

        curse.tick++;
        tickCurse(player, curse);

        if (curse.tick >= curse.duration) {
            finishCurse(player, curse);
            clearCurse(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        ACTIVE_CURSES.remove(event.getEntity().getUUID());
    }

    private static void clearCurse(ServerPlayer player) {
        if (ACTIVE_CURSES.remove(player.getUUID()) != null) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                    player, new CurseSyncPayload(player.getId(), -1, 0, 0)
            );
        }
    }

    private static void sync(ServerPlayer player, ActiveCurse curse) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                player,
                new CurseSyncPayload(player.getId(), curse.foundation.getOrdinalId(), curse.tick, curse.duration)
        );
    }

    @Nullable
    private static Foundation findImplementedFoundationInInventory(ServerPlayer player) {
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            // Stage 1: Destruction
            if (stack.is(ModItems.FOUNDATION_DESTRUCTION_ITEM.get())) {
                return Foundation.DESTRUCTION;
            }
            // Stage 2: Ideal
            if (stack.is(ModItems.FOUNDATION_IDEAL_ITEM.get())) {
                return Foundation.IDEAL;
            }
            // Stage 3: Maximum
            if (stack.is(ModItems.FOUNDATION_MAXIMUM_ITEM.get())) {
                return Foundation.MAXIMUM;
            }
            // Stage 4: Creation
            if (stack.is(ModItems.FOUNDATION_CREATION_ITEM.get())) {
                return Foundation.CREATION;
            }
            // Stage 5: Sin
            if (stack.is(ModItems.FOUNDATION_SIN_ITEM.get())) {
                return Foundation.SIN;
            }
            // Stage 6: Symmetry
            if (stack.is(ModItems.FOUNDATION_SYMMETRY_ITEM.get())) {
                return Foundation.SYMMETRY;
            }
            // Stage 7: Holiness
            if (stack.is(ModItems.FOUNDATION_HOLINESS_ITEM.get())) {
                return Foundation.HOLINESS;
            }
            // Stage 8: Nothingness
            if (stack.is(ModItems.FOUNDATION_NOTHINGNESS_ITEM.get())) {
                return Foundation.NOTHINGNESS;
            }
            // Stage 9: Primordial
            if (stack.is(ModItems.PRIMORDIAL_OOZE.get())) {
                return Foundation.PRIMORDIAL;
            }
        }
        return null;
    }

    private static int getDurationFor(Foundation foundation) {
        return switch (foundation) {
            case DESTRUCTION, IDEAL, SYMMETRY -> 60;
            case SIN, HOLINESS, NOTHINGNESS -> 65;
            case CREATION -> 70;
            case MAXIMUM -> 80;
            case PRIMORDIAL -> 90;
        };
    }

    private static void tickCurse(ServerPlayer player, ActiveCurse curse) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        switch (curse.foundation) {
            case DESTRUCTION -> {
                int amp = curse.tick > 35 ? 5 : 2;
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, amp, true, false));

                if (curse.tick == 1) {
                    level.playSound(null, player.blockPosition(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 0.7F, 1.4F);
                } else if (curse.tick == 20 || curse.tick == 40) {
                    level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 0.9F, 0.7F);
                } else if (curse.tick == 50) {
                    level.playSound(null, player.blockPosition(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
                }

                if (curse.tick % 2 == 0) {
                    int count = 2 + (curse.tick / 12);
                    level.sendParticles(
                            SCARLET_CRUMB,
                            player.getX(), player.getY() + 0.9, player.getZ(),
                            count, 0.35, 0.55, 0.35, 0.03
                    );
                }
            }
            case IDEAL -> {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 10, true, false));

                if (curse.tick == 1 || curse.tick == 20 || curse.tick == 40) {
                    level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85F, 0.9F + curse.tick * 0.01F);
                } else if (curse.tick == 50) {
                    level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.7F, 1.4F);
                }

                if (curse.tick % 2 == 0) {
                    level.sendParticles(
                            EMERALD_LIGHT,
                            player.getX(), player.getY() + 0.9, player.getZ(),
                            4, 0.45, 0.65, 0.45, 0.02
                    );
                }
            }
            case MAXIMUM -> {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 10, true, false));

                if (curse.tick < 50 && curse.tick % 6 == 1) {
                    level.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 0.65F, 0.8F + (curse.tick * 0.015F));
                } else if (curse.tick == 50) {
                    level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_ROAR, SoundSource.PLAYERS, 0.6F, 1.0F);
                    level.playSound(null, player.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.45F, 1.2F);
                    level.playSound(null, player.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.55F, 1.1F);
                }

                if (curse.tick % 2 == 0) {
                    int count = curse.tick >= 50 ? 10 : 4;
                    double spread = curse.tick >= 50 ? 0.9 : 0.45;
                    level.sendParticles(MAXIMUM_AURA, player.getX(), player.getY() + 1.0, player.getZ(), count, spread, spread, spread, 0.04);
                }
            }
            case CREATION -> {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 10, true, false));

                if (curse.tick == 1 || curse.tick == 20 || curse.tick == 40) {
                    level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.PLAYERS, 0.9F, 1.1F + curse.tick * 0.01F);
                }

                if (curse.tick % 2 == 0) {
                    level.sendParticles(CREATION_CRYSTAL, player.getX(), player.getY() + 0.9, player.getZ(), 5, 0.45, 0.7, 0.45, 0.02);
                }

                // After covering the player, Creation begins spreading around them
                if (curse.tick >= 36 && curse.tick % 6 == 0 && FoundationCreationBlock.isSpreadEnabled(level)) {
                    BlockPos origin = player.blockPosition();
                    for (int attempt = 0; attempt < 8; attempt++) {
                        BlockPos candidate = origin.offset(
                                level.random.nextIntBetweenInclusive(-2, 2),
                                level.random.nextIntBetweenInclusive(0, 2),
                                level.random.nextIntBetweenInclusive(-2, 2)
                        );
                        if (!candidate.equals(origin) && FoundationCreationBlock.canSpreadTo(level, candidate)) {
                            level.setBlockAndUpdate(candidate, ModBlocks.FOUNDATION_CREATION.get().defaultBlockState());
                            level.playSound(null, candidate, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 0.6F, 1.3F);
                            break;
                        }
                    }
                }
            }
            case SIN -> {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 10, true, false));
                if (!player.onGround()) {
                    player.setDeltaMovement(0, -0.35, 0);
                    player.hurtMarked = true;
                }

                if (curse.tick == 1 || curse.tick == 15 || curse.tick == 28) {
                    level.playSound(null, player.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.0F, 0.7F);
                } else if (curse.tick == 35 || curse.tick == 50) {
                    level.playSound(null, player.blockPosition(), SoundEvents.CHAIN_STEP, SoundSource.PLAYERS, 1.0F, 0.6F);
                }

                if (curse.tick % 2 == 0) {
                    level.sendParticles(SIN_ABYSS, player.getX(), player.getY() + 0.5, player.getZ(), 6, 0.45, 0.4, 0.45, 0.02);
                    level.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY() + 0.2, player.getZ(), 3, 0.35, 0.2, 0.35, 0.01);
                }
            }
            case SYMMETRY -> {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 10, true, false));

                if (curse.tick == 1 || curse.tick == 15 || curse.tick == 30 || curse.tick == 44) {
                    level.playSound(null, player.blockPosition(), SoundEvents.GLASS_HIT, SoundSource.PLAYERS, 0.9F, 1.1F + curse.tick * 0.01F);
                } else if (curse.tick == 52) {
                    level.playSound(null, player.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.0F, 0.9F);
                }

                if (curse.tick % 3 == 0) {
                    level.sendParticles(SYMMETRY_SHARD, player.getX(), player.getY() + 1.0, player.getZ(), 4, 0.4, 0.5, 0.4, 0.02);
                }
            }
            case HOLINESS -> {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 10, true, false));

                if (curse.tick == 1) {
                    level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8F, 1.3F);
                } else if (curse.tick == 18 || curse.tick == 35 || curse.tick == 50) {
                    level.playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.9F, 1.1F + curse.tick * 0.008F);
                }

                if (curse.tick % 2 == 0) {
                    level.sendParticles(HOLINESS_GOLD, player.getX(), player.getY() + 0.9, player.getZ(), 5, 0.55, 0.7, 0.55, 0.02);
                    level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.0, player.getZ(), 1, 0.4, 0.5, 0.4, 0.01);
                }
            }
            case NOTHINGNESS -> {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 10, true, false));

                if (curse.tick == 1) {
                    level.playSound(null, player.blockPosition(), SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 0.55F, 0.6F);
                } else if (curse.tick == 25) {
                    level.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.85F, 0.55F);
                }

                if (curse.tick % 2 == 0) {
                    level.sendParticles(NOTHINGNESS_VOID, player.getX(), player.getY() + 0.15, player.getZ(), 6, 0.65, 0.15, 0.65, 0.02);
                }
            }
            case PRIMORDIAL -> {
                // Phase 1: Legs give out
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 20, true, false));
                if (curse.tick == 1) {
                    level.playSound(null, player.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.0F, 0.5F);
                }

                // Phase 2: Player goes blind
                if (curse.tick >= 30) {
                    player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, true, false));
                    player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40, 0, true, false));
                }
                if (curse.tick == 30) {
                    level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.0F, 0.8F);
                }

                // Phase 3: Drowning in Primordial ooze
                if (curse.tick == 60 || curse.tick == 75) {
                    level.playSound(null, player.blockPosition(), SoundEvents.BUCKET_EMPTY_LAVA, SoundSource.PLAYERS, 0.9F, 0.6F);
                }

                if (curse.tick % 2 == 0) {
                    int count = curse.tick >= 60 ? 10 : 5;
                    level.sendParticles(PRIMORDIAL_OOZE_DUST, player.getX(), player.getY() + 0.4, player.getZ(), count, 0.65, 0.35, 0.65, 0.03);
                }
            }
        }
    }

    private static void finishCurse(ServerPlayer player, ActiveCurse curse) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        BlockPos pos = player.blockPosition();

        switch (curse.foundation) {
            case DESTRUCTION -> {
                consumeOneItem(player, ModItems.FOUNDATION_DESTRUCTION_ITEM.get());

                level.sendParticles(SCARLET_CRUMB, player.getX(), player.getY() + 0.9, player.getZ(), 45, 0.5, 0.7, 0.5, 0.12);
                level.sendParticles(ParticleTypes.CRIT, player.getX(), player.getY() + 0.9, player.getZ(), 25, 0.4, 0.6, 0.4, 0.25);
                level.playSound(null, pos, SoundEvents.WITHER_BREAK_BLOCK, SoundSource.PLAYERS, 0.8F, 1.2F);

                level.setBlockAndUpdate(pos, ModBlocks.FOUNDATION_DESTRUCTION.get().defaultBlockState());
                player.hurt(ModDamageTypes.of(level, curse.foundation), Float.MAX_VALUE);
            }
            case IDEAL -> {
                consumeOneItem(player, ModItems.FOUNDATION_IDEAL_ITEM.get());

                level.sendParticles(EMERALD_LIGHT, player.getX(), player.getY() + 0.6, player.getZ(), 40, 0.45, 0.55, 0.45, 0.08);
                level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 0.6, player.getZ(), 18, 0.4, 0.5, 0.4, 0.08);
                level.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.9F, 1.25F);

                level.setBlockAndUpdate(pos, ModBlocks.FOUNDATION_IDEAL.get().defaultBlockState());
                player.hurt(ModDamageTypes.of(level, curse.foundation), Float.MAX_VALUE);
            }
            case MAXIMUM -> {
                consumeOneItem(player, ModItems.FOUNDATION_MAXIMUM_ITEM.get());

                level.sendParticles(MAXIMUM_AURA, player.getX(), player.getY() + 1.0, player.getZ(), 55, 0.9, 1.0, 0.9, 0.16);
                level.sendParticles(ParticleTypes.EXPLOSION, player.getX(), player.getY() + 1.0, player.getZ(), 3, 0.3, 0.3, 0.3, 0.0);
                level.playSound(null, pos, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.55F, 0.9F);
                level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.8F, 0.6F);

                level.setBlockAndUpdate(pos, ModBlocks.FOUNDATION_MAXIMUM.get().defaultBlockState());
                player.hurt(ModDamageTypes.of(level, curse.foundation), Float.MAX_VALUE);
            }
            case CREATION -> {
                consumeOneItem(player, ModItems.FOUNDATION_CREATION_ITEM.get());

                level.sendParticles(CREATION_CRYSTAL, player.getX(), player.getY() + 0.9, player.getZ(), 50, 0.6, 0.8, 0.6, 0.12);
                level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 0.9, player.getZ(), 24, 0.5, 0.7, 0.5, 0.10);
                level.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.0F, 1.2F);

                level.setBlockAndUpdate(pos, ModBlocks.FOUNDATION_CREATION.get().defaultBlockState());
                player.hurt(ModDamageTypes.of(level, curse.foundation), Float.MAX_VALUE);
            }
            case SIN -> {
                consumeOneItem(player, ModItems.FOUNDATION_SIN_ITEM.get());

                level.sendParticles(SIN_ABYSS, player.getX(), player.getY() + 0.5, player.getZ(), 45, 0.5, 0.5, 0.5, 0.10);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, player.getX(), player.getY() + 0.3, player.getZ(), 18, 0.4, 0.3, 0.4, 0.05);
                level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.0F, 0.55F);
                level.playSound(null, pos, SoundEvents.WITHER_HURT, SoundSource.PLAYERS, 0.5F, 0.6F);

                level.setBlockAndUpdate(pos, ModBlocks.FOUNDATION_SIN.get().defaultBlockState());
                player.hurt(ModDamageTypes.of(level, curse.foundation), Float.MAX_VALUE);
            }
            case SYMMETRY -> {
                consumeOneItem(player, ModItems.FOUNDATION_SYMMETRY_ITEM.get());

                level.sendParticles(SYMMETRY_SHARD, player.getX(), player.getY() + 0.9, player.getZ(), 40, 0.5, 0.6, 0.5, 0.14);
                level.playSound(null, pos, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.0F, 0.7F);
                level.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.9F, 1.2F);

                level.setBlockAndUpdate(pos, ModBlocks.FOUNDATION_SYMMETRY.get().defaultBlockState());
                player.hurt(ModDamageTypes.of(level, curse.foundation), Float.MAX_VALUE);
            }
            case HOLINESS -> {
                consumeOneItem(player, ModItems.FOUNDATION_HOLINESS_ITEM.get());

                level.sendParticles(HOLINESS_GOLD, player.getX(), player.getY() + 0.9, player.getZ(), 50, 0.5, 0.6, 0.5, 0.12);
                level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 0.9, player.getZ(), 24, 0.45, 0.6, 0.45, 0.10);
                level.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.9F, 1.4F);

                level.setBlockAndUpdate(pos, ModBlocks.FOUNDATION_HOLINESS.get().defaultBlockState());
                player.hurt(ModDamageTypes.of(level, curse.foundation), Float.MAX_VALUE);
            }
            case NOTHINGNESS -> {
                consumeOneItem(player, ModItems.FOUNDATION_NOTHINGNESS_ITEM.get());

                level.sendParticles(NOTHINGNESS_VOID, player.getX(), player.getY() + 0.4, player.getZ(), 40, 0.6, 0.3, 0.6, 0.08);
                level.playSound(null, pos, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.9F, 0.5F);

                level.setBlockAndUpdate(pos, ModBlocks.FOUNDATION_NOTHINGNESS.get().defaultBlockState());
                player.hurt(ModDamageTypes.of(level, curse.foundation), Float.MAX_VALUE);
            }
            case PRIMORDIAL -> {
                consumeOneItem(player, ModItems.PRIMORDIAL_OOZE.get());

                level.sendParticles(PRIMORDIAL_OOZE_DUST, player.getX(), player.getY() + 0.5, player.getZ(), 50, 0.7, 0.5, 0.7, 0.10);
                level.playSound(null, pos, SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.0F, 0.4F);
                level.playSound(null, pos, SoundEvents.WITHER_HURT, SoundSource.PLAYERS, 0.6F, 0.55F);

                level.setBlockAndUpdate(pos, ModBlocks.FOUNDATION_PRIMORDIAL.get().defaultBlockState());
                player.hurt(ModDamageTypes.of(level, curse.foundation), Float.MAX_VALUE);
            }
        }
    }

    private static void consumeOneItem(ServerPlayer player, Item item) {
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.is(item)) {
                stack.shrink(1);
                return;
            }
        }
    }
}
