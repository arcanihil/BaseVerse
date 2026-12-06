package com.arcanihil.baseverse.stats;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.network.LifeStatsPayloads.SyncLifeStatsPayload;
import com.arcanihil.baseverse.path.ModAttachments;
import com.arcanihil.baseverse.stats.LifeStatsData.AspectStat;
import com.arcanihil.baseverse.stats.LifeStatsData.BodyPerks;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Handles Body XP/exhaustion from sprinting, jumping, mining, and killing mobs,
 * awards skill points every 5th level, applies Body perk attributes, and executes Body Dash.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID)
public class LifeStatsManager {
    private static final ResourceLocation STRENGTH_MOD_ID = ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "perk_body_strength");
    private static final ResourceLocation HEALTH_MOD_ID = ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "perk_body_health");
    private static final ResourceLocation MINING_MOD_ID = ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "perk_body_mining");

    private static final Map<UUID, Long> DASH_COOLDOWN = new HashMap<>();

    public static void sync(ServerPlayer player, LifeStatsData data) {
        LifeStatsData prev = player.getData(ModAttachments.LIFE_STATS.get());
        player.setData(ModAttachments.LIFE_STATS.get(), data);
        PacketDistributor.sendToPlayer(player, new SyncLifeStatsPayload(data));

        if (data.skillPoints() > prev.skillPoints()) {
            int gained = data.skillPoints() - prev.skillPoints();
            player.sendSystemMessage(Component.translatable("message.baseverse.skill_point_gained", gained, data.skillPoints()));
            player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7F, 1.3F);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            applyBodyAttributes(player, player.getData(ModAttachments.LIFE_STATS.get()));
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            applyBodyAttributes(player, player.getData(ModAttachments.LIFE_STATS.get()));
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.isCreative() || player.isSpectator() || !player.isAlive()) {
            return;
        }

        LifeStatsData data = player.getData(ModAttachments.LIFE_STATS.get());
        if (data.body().exhausted() && player.isSprinting()) {
            player.setSprinting(false);
        }

        if (player.tickCount % 10 != 0) {
            return;
        }

        BodyPerks perks = data.bodyPerks();
        AspectStat body = data.body();
        AspectStat magic = data.magic();
        AspectStat soul = data.soul();
        AspectStat mind = data.mind();

        boolean wasBodyExhausted = body.exhausted();
        boolean wasMagicExhausted = magic.exhausted();
        LifeStatsData updated = data;
        boolean changed = false;

        if (wasBodyExhausted) {
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 30, 0, true, false));
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 0, true, false));
            float rec = (player.onGround() ? 1.0F : 0.4F) * perks.recoveryFactor();
            body = body.recoverExhaustion(rec);
            updated = updated.withBody(body);
            changed = true;
            if (!body.exhausted()) {
                player.displayClientMessage(Component.translatable("message.baseverse.body_recovered"), true);
            }
        } else if (player.isSprinting()) {
            body = body.addEarlyMethodXp(4).addExhaustion(1.5F * perks.staminaCostFactor());
            updated = updated.withBody(body);
            changed = true;
            if (body.exhausted()) {
                applyBodyExhaustionPenalty(player);
            }
        } else if (player.onGround() && body.exhaustion() > 0.0F) {
            body = body.recoverExhaustion(1.0F * perks.recoveryFactor());
            updated = updated.withBody(body);
            changed = true;
        }

        if (wasMagicExhausted) {
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 30, 0, true, false));
            magic = magic.recoverExhaustion(0.9F);
            updated = updated.withMagic(magic);
            changed = true;
            if (!magic.exhausted()) {
                player.displayClientMessage(Component.translatable("message.baseverse.magic_recovered"), true);
            }
        } else if (magic.exhaustion() > 0.0F) {
            magic = magic.recoverExhaustion(0.9F);
            updated = updated.withMagic(magic);
            changed = true;
        }

        if (soul.exhaustion() > 0.0F) {
            updated = updated.withSoul(soul.recoverExhaustion(0.8F));
            changed = true;
        }
        if (mind.exhaustion() > 0.0F) {
            updated = updated.withMind(mind.recoverExhaustion(0.8F));
            changed = true;
        }

        if (changed) {
            sync(player, updated);
        }
    }

    @SubscribeEvent
    public static void onPlayerJump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.isCreative() || player.isSpectator()) {
            return;
        }
        LifeStatsData data = player.getData(ModAttachments.LIFE_STATS.get());
        if (data.body().exhausted()) {
            return;
        }
        float cost = 2.4F * data.bodyPerks().staminaCostFactor();
        AspectStat body = data.body().addEarlyMethodXp(6).addExhaustion(cost);
        if (body.exhausted()) {
            applyBodyExhaustionPenalty(player);
        }
        sync(player, data.withBody(body));
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        if (player.isCreative() || player.isSpectator()) {
            return;
        }
        LifeStatsData data = player.getData(ModAttachments.LIFE_STATS.get());
        if (data.body().exhausted()) {
            return;
        }
        float cost = 0.6F * data.bodyPerks().staminaCostFactor();
        AspectStat body = data.body().addEarlyMethodXp(3).addExhaustion(cost);
        if (body.exhausted()) {
            applyBodyExhaustionPenalty(player);
        }
        sync(player, data.withBody(body));
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.isCreative() || player.isSpectator() || event.getEntity() == player) {
            return;
        }
        LifeStatsData data = player.getData(ModAttachments.LIFE_STATS.get());
        if (data.body().exhausted()) {
            return;
        }
        float cost = 1.0F * data.bodyPerks().staminaCostFactor();
        AspectStat body = data.body().addEarlyMethodXp(8).addExhaustion(cost);
        if (body.exhausted()) {
            applyBodyExhaustionPenalty(player);
        }
        sync(player, data.withBody(body));
    }

    public static void tryUpgradeBodyPerk(ServerPlayer player, String perkId) {
        LifeStatsData data = player.getData(ModAttachments.LIFE_STATS.get());
        if (data.skillPoints() <= 0) {
            return;
        }
        BodyPerks perks = data.bodyPerks();
        BodyPerks next = switch (perkId) {
            case "stamina" -> perks.staminaRank() < 3
                    ? new BodyPerks(perks.staminaRank() + 1, perks.strengthRank(), perks.healthRank(), perks.miningRank(), perks.dashUnlocked())
                    : null;
            case "strength" -> perks.strengthRank() < 3
                    ? new BodyPerks(perks.staminaRank(), perks.strengthRank() + 1, perks.healthRank(), perks.miningRank(), perks.dashUnlocked())
                    : null;
            case "health" -> perks.healthRank() < 3
                    ? new BodyPerks(perks.staminaRank(), perks.strengthRank(), perks.healthRank() + 1, perks.miningRank(), perks.dashUnlocked())
                    : null;
            case "mining" -> perks.miningRank() < 3
                    ? new BodyPerks(perks.staminaRank(), perks.strengthRank(), perks.healthRank(), perks.miningRank() + 1, perks.dashUnlocked())
                    : null;
            case "dash" -> !perks.dashUnlocked()
                    ? new BodyPerks(perks.staminaRank(), perks.strengthRank(), perks.healthRank(), perks.miningRank(), true)
                    : null;
            default -> null;
        };

        if (next == null) {
            return;
        }
        LifeStatsData updated = data.withPerkPurchase(1, next);
        sync(player, updated);
        applyBodyAttributes(player, updated);
        player.level().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.25F);
    }

    public static void tryActivateBodyDash(ServerPlayer player) {
        LifeStatsData data = player.getData(ModAttachments.LIFE_STATS.get());
        if (!data.bodyPerks().dashUnlocked()) {
            return;
        }
        if (data.body().exhausted()) {
            player.displayClientMessage(Component.translatable("message.baseverse.body_exhausted_locked"), true);
            return;
        }

        long now = player.level().getGameTime();
        long last = DASH_COOLDOWN.getOrDefault(player.getUUID(), -100L);
        if (now - last < 40L) {
            return;
        }
        DASH_COOLDOWN.put(player.getUUID(), now);

        Vec3 look = player.getLookAngle();
        Vec3 horizontal = new Vec3(look.x, 0.0, look.z);
        if (horizontal.lengthSqr() < 1.0E-4) {
            horizontal = player.getForward();
        }
        Vec3 dashVec = horizontal.normalize().scale(1.25).add(0.0, 0.32, 0.0);
        player.setDeltaMovement(dashVec);
        player.hurtMarked = true;

        if (player.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.3, player.getZ(), 14, 0.25, 0.15, 0.25, 0.06);
            serverLevel.playSound(null, player.blockPosition(), SoundEvents.WIND_CHARGE_THROW, SoundSource.PLAYERS, 0.8F, 1.1F);
        }

        if (!player.isCreative() && !player.isSpectator()) {
            float cost = 22.0F * data.bodyPerks().staminaCostFactor();
            AspectStat body = data.body().addExhaustion(cost);
            if (body.exhausted()) {
                applyBodyExhaustionPenalty(player);
            }
            sync(player, data.withBody(body));
        }
    }

    public static void applyBodyAttributes(ServerPlayer player, LifeStatsData data) {
        BodyPerks perks = data.bodyPerks();

        AttributeInstance dmg = player.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmg != null) {
            dmg.removeModifier(STRENGTH_MOD_ID);
            if (perks.strengthRank() > 0) {
                dmg.addPermanentModifier(new AttributeModifier(STRENGTH_MOD_ID, perks.strengthRank() * 1.0, AttributeModifier.Operation.ADD_VALUE));
            }
        }

        AttributeInstance hp = player.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) {
            hp.removeModifier(HEALTH_MOD_ID);
            if (perks.healthRank() > 0) {
                hp.addPermanentModifier(new AttributeModifier(HEALTH_MOD_ID, perks.healthRank() * 2.0, AttributeModifier.Operation.ADD_VALUE));
            }
            if (player.getHealth() > player.getMaxHealth()) {
                player.setHealth(player.getMaxHealth());
            }
        }

        AttributeInstance mine = player.getAttribute(Attributes.BLOCK_BREAK_SPEED);
        if (mine != null) {
            mine.removeModifier(MINING_MOD_ID);
            if (perks.miningRank() > 0) {
                mine.addPermanentModifier(new AttributeModifier(MINING_MOD_ID, perks.miningRank() * 0.15, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
        }
    }

    private static void applyBodyExhaustionPenalty(ServerPlayer player) {
        player.setSprinting(false);
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0, true, false));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0, true, false));
        player.displayClientMessage(Component.translatable("message.baseverse.body_exhausted_triggered"), true);
    }
}
