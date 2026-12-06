package com.arcanihil.baseverse.magic.high;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.ModItems;
import com.arcanihil.baseverse.path.ModAttachments;
import com.arcanihil.baseverse.path.StudyPath;
import com.arcanihil.baseverse.stats.LifeStatsData;
import com.arcanihil.baseverse.stats.LifeStatsManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Handles Non-Verbal High Magic Numpad bindings and the 5 touch/utility spells:
 * Fire (smelt in hand), Water (place source), Air (push mobs ~2 blocks),
 * Earth (10s bare-hand stone harvest), Ice (60s Frost Walk + lava freeze + magma immunity).
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID)
public class NonVerbalMagicManager {
    public static final List<String> HIGH_NONVERBAL_SPELLS = List.of(
            "nv_high_fire",
            "nv_high_water",
            "nv_high_air",
            "nv_high_earth",
            "nv_high_ice"
    );

    private static final Map<UUID, Long> EARTH_TOUCH_UNTIL = new HashMap<>();
    private static final Map<UUID, Long> ICE_WALK_UNTIL = new HashMap<>();

    public static void bindSpell(ServerPlayer player, int slot, String spellId) {
        if (slot < 1 || slot > 9) {
            return;
        }
        if (spellId != null && !spellId.isEmpty() && !HIGH_NONVERBAL_SPELLS.contains(spellId)) {
            return;
        }
        LifeStatsData data = player.getData(ModAttachments.LIFE_STATS.get());
        LifeStatsData updated = data.withTree(data.tree().withNumpadSpell(slot, spellId));
        LifeStatsManager.sync(player, updated);
    }

    public static void castSlot(ServerPlayer player, int slot) {
        if (slot < 1 || slot > 9) {
            return;
        }
        LifeStatsData stats = player.getData(ModAttachments.LIFE_STATS.get());
        String spellId = stats.tree().getNumpadSpell(slot);
        if (spellId.isEmpty()) {
            return;
        }

        StudyPath path = player.getData(ModAttachments.STUDY_PATH.get());
        if (path != StudyPath.MAGICAL || !stats.magic().unlocked()) {
            player.displayClientMessage(Component.translatable("message.baseverse.high_magic_need_awakened"), true);
            return;
        }
        if (stats.tree().magicNodeRank("ms_high_low_nonverbal") <= 0) {
            player.displayClientMessage(Component.translatable("message.baseverse.high_magic_need_nonverbal_low"), true);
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

        boolean success = switch (spellId) {
            case "nv_high_fire" -> castFireSmelt(player);
            case "nv_high_water" -> castWaterSource(player);
            case "nv_high_air" -> castAirPush(player);
            case "nv_high_earth" -> castEarthHarvest(player);
            case "nv_high_ice" -> castIceWalk(player);
            default -> false;
        };

        if (!success) {
            return;
        }

        float baseCost = switch (spellId) {
            case "nv_high_fire" -> 8.0F;
            case "nv_high_water", "nv_high_air" -> 10.0F;
            case "nv_high_earth" -> 12.0F;
            default -> 15.0F;
        };
        float scaledCost = baseCost * stats.tree().schoolExhaustionFactor("high");
        LifeStatsData.AspectStat updatedMagic = stats.magic()
                .addXp(10)
                .addExhaustion(scaledCost, stats.magicMaxExhaustion());
        LifeStatsManager.sync(player, stats.withMagic(updatedMagic));
        if (updatedMagic.exhausted()) {
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0, true, false));
            player.displayClientMessage(Component.translatable("message.baseverse.magic_exhausted_triggered"), true);
        }
    }

    private static boolean castFireSmelt(ServerPlayer player) {
        InteractionHand hand = !player.getMainHandItem().isEmpty() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.baseverse.nv_fire_empty"), true);
            return false;
        }

        ServerLevel level = player.serverLevel();
        Optional<RecipeHolder<SmeltingRecipe>> recipe = level.getRecipeManager()
                .getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(stack), level);
        if (recipe.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.baseverse.nv_fire_cannot_smelt"), true);
            return false;
        }

        ItemStack result = recipe.get().value().assemble(new SingleRecipeInput(stack), level.registryAccess());
        if (result.isEmpty()) {
            return false;
        }

        stack.shrink(1);
        if (!player.getInventory().add(result)) {
            player.drop(result, false);
        }
        level.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 1.1, player.getZ(), 10, 0.25, 0.25, 0.25, 0.03);
        level.playSound(null, player.blockPosition(), SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.PLAYERS, 0.9F, 1.1F);
        return true;
    }

    private static boolean castWaterSource(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        HitResult hit = player.pick(4.5, 0.0F, false);
        BlockPos targetPos = hit instanceof BlockHitResult bhr && hit.getType() == HitResult.Type.BLOCK
                ? bhr.getBlockPos().relative(bhr.getDirection())
                : player.blockPosition();

        if (!level.getBlockState(targetPos).canBeReplaced()) {
            return false;
        }
        level.setBlock(targetPos, Blocks.WATER.defaultBlockState(), 3);
        level.sendParticles(ParticleTypes.SPLASH, targetPos.getX() + 0.5, targetPos.getY() + 0.5, targetPos.getZ() + 0.5, 14, 0.3, 0.3, 0.3, 0.05);
        level.playSound(null, targetPos, SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 0.9F, 1.0F);
        return true;
    }

    private static boolean castAirPush(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Vec3 center = player.position();
        AABB box = player.getBoundingBox().inflate(4.0, 2.0, 4.0);
        for (Entity e : level.getEntities(player, box, ent -> ent instanceof LivingEntity && ent.isAlive())) {
            Vec3 diff = e.position().subtract(center);
            Vec3 horiz = new Vec3(diff.x, 0.0, diff.z);
            Vec3 dir = horiz.lengthSqr() > 1.0E-4 ? horiz.normalize() : player.getForward();
            e.push(dir.x * 0.95, 0.32, dir.z * 0.95);
            e.hurtMarked = true;
        }
        level.sendParticles(ParticleTypes.CLOUD, center.x, center.y + 0.6, center.z, 24, 1.2, 0.2, 1.2, 0.08);
        level.playSound(null, player.blockPosition(), SoundEvents.WIND_CHARGE_THROW, SoundSource.PLAYERS, 1.0F, 1.2F);
        return true;
    }

    private static boolean castEarthHarvest(ServerPlayer player) {
        long until = player.serverLevel().getGameTime() + 200L; // 10 seconds
        EARTH_TOUCH_UNTIL.put(player.getUUID(), until);
        player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 200, 1, true, true));
        player.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.0, player.getZ(), 12, 0.4, 0.4, 0.4, 0.05);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.STONE_PLACE, SoundSource.PLAYERS, 0.9F, 0.9F);
        player.displayClientMessage(Component.translatable("message.baseverse.nv_earth_active"), true);
        return true;
    }

    private static boolean castIceWalk(ServerPlayer player) {
        long until = player.serverLevel().getGameTime() + 1200L; // 60 seconds
        ICE_WALK_UNTIL.put(player.getUUID(), until);
        player.serverLevel().sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY() + 0.5, player.getZ(), 20, 0.5, 0.3, 0.5, 0.05);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.GLASS_PLACE, SoundSource.PLAYERS, 0.9F, 1.4F);
        player.displayClientMessage(Component.translatable("message.baseverse.nv_ice_active"), true);
        return true;
    }

    public static boolean hasEarthTouch(ServerPlayer player) {
        Long until = EARTH_TOUCH_UNTIL.get(player.getUUID());
        return until != null && player.serverLevel().getGameTime() <= until;
    }

    public static boolean hasIceWalk(ServerPlayer player) {
        Long until = ICE_WALK_UNTIL.get(player.getUUID());
        return until != null && player.serverLevel().getGameTime() <= until;
    }

    @SubscribeEvent
    public static void onHarvestCheck(PlayerEvent.HarvestCheck event) {
        if (event.getEntity() instanceof ServerPlayer player && hasEarthTouch(player)) {
            if (event.getTargetBlock().getDestroySpeed(player.level(), BlockPos.ZERO) >= 0.0F) {
                event.setCanHarvest(true);
            }
        }
    }

    @SubscribeEvent
    public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (event.getEntity() instanceof ServerPlayer player && hasEarthTouch(player)) {
            if (event.getNewSpeed() < 6.0F) {
                event.setNewSpeed(6.0F);
            }
        }
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && hasIceWalk(player)) {
            if (event.getSource().is(DamageTypes.HOT_FLOOR)) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !hasIceWalk(player)) {
            return;
        }
        if (player.tickCount % 2 != 0) {
            return;
        }
        ServerLevel level = player.serverLevel();
        BlockPos feet = player.blockPosition().below();
        for (BlockPos p : BlockPos.betweenClosed(feet.offset(-2, 0, -2), feet.offset(2, 0, 2))) {
            BlockState s = level.getBlockState(p);
            if (s.is(Blocks.WATER) && s.getFluidState().isSource()) {
                level.setBlock(p, Blocks.FROSTED_ICE.defaultBlockState(), 3);
            } else if (s.is(Blocks.LAVA)) {
                level.setBlock(p, (s.getFluidState().isSource() ? Blocks.OBSIDIAN : Blocks.COBBLESTONE).defaultBlockState(), 3);
            }
        }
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
