package com.arcanihil.baseverse.stats;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.network.LifeStatsPayloads.SyncLifeStatsPayload;
import com.arcanihil.baseverse.path.ModAttachments;
import com.arcanihil.baseverse.stats.LifeStatsData.AspectStat;
import com.arcanihil.baseverse.stats.LifeStatsData.SkillTreeData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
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
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Handles Body XP/exhaustion from sprinting, jumping, mining, and killing mobs,
 * awards skill points every 5th level, applies Sprint/Jump/Mining/Combat attributes, and executes Body Dash.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID)
public class LifeStatsManager {
    private static final ResourceLocation SPRINT_MOD_ID = ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "perk_body_sprint");
    private static final ResourceLocation JUMP_MOD_ID = ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "perk_body_jump");
    private static final ResourceLocation FALL_MOD_ID = ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "perk_body_safe_fall");
    private static final ResourceLocation MINING_MOD_ID = ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "perk_body_mining");
    private static final ResourceLocation COMBAT_DMG_MOD_ID = ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "perk_body_combat_dmg");
    private static final ResourceLocation COMBAT_SPD_MOD_ID = ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "perk_body_combat_spd");
    private static final ResourceLocation HEALTH_MOD_ID = ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "perk_body_health");
    private static final ResourceLocation WATER_SPD_MOD_ID = ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "perk_body_wind_step");
    private static final ResourceLocation ARMOR_MOD_ID = ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "perk_body_iron_skin");
    private static final ResourceLocation TOUGHNESS_MOD_ID = ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "perk_body_toughness");
    private static final ResourceLocation REACH_BLOCK_MOD_ID = ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "perk_body_reach_block");
    private static final ResourceLocation REACH_ENTITY_MOD_ID = ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "perk_body_reach_entity");
    private static final ResourceLocation KNOCKBACK_MOD_ID = ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "perk_body_knockback_res");

    private static final Map<UUID, Long> DASH_COOLDOWN = new HashMap<>();

    public static void sync(ServerPlayer player, LifeStatsData data) {
        LifeStatsData prev = player.getData(ModAttachments.LIFE_STATS.get());
        player.setData(ModAttachments.LIFE_STATS.get(), data);
        PacketDistributor.sendToPlayer(player, new SyncLifeStatsPayload(data));

        notifyPointsGained(player, "hud.baseverse.stat.body", prev.body().points(), data.body().points());
        notifyPointsGained(player, "hud.baseverse.stat.magic", prev.magic().points(), data.magic().points());
        notifyPointsGained(player, "hud.baseverse.stat.soul", prev.soul().points(), data.soul().points());
        notifyPointsGained(player, "hud.baseverse.stat.mind", prev.mind().points(), data.mind().points());
    }

    private static void notifyPointsGained(ServerPlayer player, String aspectKey, int oldPts, int newPts) {
        if (newPts > oldPts) {
            player.sendSystemMessage(Component.translatable(
                    "message.baseverse.aspect_point_gained",
                    Component.translatable(aspectKey),
                    newPts - oldPts,
                    newPts
            ));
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
        if (player.tickCount % 10 != 0) {
            return;
        }

        LifeStatsData data = player.getData(ModAttachments.LIFE_STATS.get());
        LifeStatsData heldUpdated = recordHeldHands(player, data);
        if (!heldUpdated.equals(data)) {
            data = heldUpdated;
            sync(player, data);
        }

        if (player.isCreative() || player.isSpectator() || !player.isAlive()) {
            return;
        }

        if (data.body().exhausted() && player.isSprinting()) {
            player.setSprinting(false);
        }

        SkillTreeData tree = data.tree();
        AspectStat body = data.body();
        AspectStat magic = data.magic();
        AspectStat soul = data.soul();
        AspectStat mind = data.mind();

        boolean wasBodyExhausted = body.exhausted();
        boolean wasMagicExhausted = magic.exhausted();
        LifeStatsData updated = data;
        boolean changed = false;

        boolean sleeping = player.isSleeping();
        float bedBonus = sleeping ? 4.0F : 0.0F;

        if (wasBodyExhausted) {
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 30, 0, true, false));
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 0, true, false));
            float rec = ((player.onGround() ? 1.0F : 0.4F) + bedBonus) * tree.bodyRecoveryMultiplier();
            body = body.recoverExhaustion(rec);
            updated = updated.withBody(body);
            changed = true;
            if (!body.exhausted()) {
                player.displayClientMessage(Component.translatable("message.baseverse.body_recovered"), true);
            }
        } else if (player.isSprinting()) {
            float weightMult = TrainingWeightsItem.getBodyXpMultiplier(player);
            body = body.addWeightedEarlyMethodXp(4, weightMult)
                    .addExhaustion(1.5F * tree.sprintCostFactor(), data.bodyMaxExhaustion());
            updated = updated.withBody(body);
            changed = true;
            if (body.exhausted()) {
                applyBodyExhaustionPenalty(player);
            }
        } else if ((player.onGround() || sleeping) && body.exhaustion() > 0.0F) {
            body = body.recoverExhaustion((1.0F + bedBonus) * tree.bodyRecoveryMultiplier());
            updated = updated.withBody(body);
            changed = true;
        }

        if (wasMagicExhausted) {
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 30, 0, true, false));
            magic = magic.recoverExhaustion(0.9F + bedBonus);
            updated = updated.withMagic(magic);
            changed = true;
            if (!magic.exhausted()) {
                player.displayClientMessage(Component.translatable("message.baseverse.magic_recovered"), true);
            }
        } else if (magic.exhaustion() > 0.0F) {
            magic = magic.recoverExhaustion(0.9F + bedBonus);
            updated = updated.withMagic(magic);
            changed = true;
        }

        if (soul.exhaustion() > 0.0F) {
            updated = updated.withSoul(soul.recoverExhaustion(0.8F + bedBonus));
            changed = true;
        }
        if (mind.exhaustion() > 0.0F) {
            updated = updated.withMind(mind.recoverExhaustion(0.8F + bedBonus));
            changed = true;
        }

        if (changed) {
            sync(player, updated);
        }
    }

    @SubscribeEvent
    public static void onPlayerWakeUp(PlayerWakeUpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.wakeImmediately()) {
            return;
        }
        LifeStatsData data = player.getData(ModAttachments.LIFE_STATS.get());
        LifeStatsData cleared = data
                .withMagic(data.magic().clearExhaustion())
                .withSoul(data.soul().clearExhaustion())
                .withBody(data.body().clearExhaustion())
                .withMind(data.mind().clearExhaustion());
        if (!cleared.equals(data)) {
            sync(player, cleared);
            player.removeEffect(MobEffects.WEAKNESS);
            player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            player.displayClientMessage(Component.translatable("message.baseverse.sleep_recovered"), true);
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
        float cost = 2.4F * data.tree().jumpCostFactor();
        float weightMult = TrainingWeightsItem.getBodyXpMultiplier(player);
        AspectStat body = data.body().addWeightedEarlyMethodXp(6, weightMult).addExhaustion(cost, data.bodyMaxExhaustion());
        if (body.exhausted()) {
            applyBodyExhaustionPenalty(player);
        }
        sync(player, data.withBody(body));
    }

    @SubscribeEvent
    public static void onPlayerFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        LifeStatsData data = player.getData(ModAttachments.LIFE_STATS.get());
        int feather = data.tree().bodyFeatherLanding();
        if (feather > 0) {
            event.setDamageMultiplier(Math.max(0.40F, event.getDamageMultiplier() - feather * 0.12F));
        }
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
        float cost = 0.6F * data.tree().miningCostFactor();
        AspectStat body = data.body().addEarlyMethodXp(3).addExhaustion(cost, data.bodyMaxExhaustion());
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
        float weightMult = TrainingWeightsItem.getBodyXpMultiplier(player);
        AspectStat body = data.body().addWeightedEarlyMethodXp(8, weightMult).addExhaustion(1.0F, data.bodyMaxExhaustion());
        int bloodlust = data.tree().bodyBloodlust();
        if (bloodlust > 0) {
            player.heal(bloodlust * 0.75F);
            body = body.recoverExhaustion(bloodlust * 2.0F);
        }
        if (body.exhausted()) {
            applyBodyExhaustionPenalty(player);
        }
        sync(player, data.withBody(body));
    }

    public static void tryUpgradeBodyPerk(ServerPlayer player, String perkId) {
        LifeStatsData data = player.getData(ModAttachments.LIFE_STATS.get());
        SkillTreeData t = data.tree();

        LifeStatsData updated = switch (perkId) {
            case "magic_limit" -> (data.magic().unlocked() && data.magic().points() > 0 && !t.magicLimit())
                    ? data.withMagic(data.magic().spendPoint()).withTree(t.withCoreFlags(true, t.magicMindful(), t.soulLimit(), t.bodyLimit(), t.mindLimit(), t.bodySprint(), t.bodyJump(), t.bodyMining(), t.bodyCombat(), t.bodyHealth(), t.bodyDash()))
                    : null;
            case "magic_mindful" -> (data.magic().points() > 0 && t.magicLimit() && !t.magicMindful())
                    ? data.withMagic(data.magic().spendPoint()).withTree(t.withCoreFlags(t.magicLimit(), true, t.soulLimit(), t.bodyLimit(), t.mindLimit(), t.bodySprint(), t.bodyJump(), t.bodyMining(), t.bodyCombat(), t.bodyHealth(), t.bodyDash()))
                    : null;
            case "soul_limit" -> (data.soul().unlocked() && data.soul().points() > 0 && !t.soulLimit())
                    ? data.withSoul(data.soul().spendPoint()).withTree(t.withCoreFlags(t.magicLimit(), t.magicMindful(), true, t.bodyLimit(), t.mindLimit(), t.bodySprint(), t.bodyJump(), t.bodyMining(), t.bodyCombat(), t.bodyHealth(), t.bodyDash()))
                    : null;
            case "body_limit" -> (data.body().unlocked() && data.body().points() > 0 && !t.bodyLimit())
                    ? data.withBody(data.body().spendPoint()).withTree(t.withCoreFlags(t.magicLimit(), t.magicMindful(), t.soulLimit(), true, t.mindLimit(), t.bodySprint(), t.bodyJump(), t.bodyMining(), t.bodyCombat(), t.bodyHealth(), t.bodyDash()))
                    : null;
            case "mind_limit" -> (data.mind().unlocked() && data.mind().points() > 0 && !t.mindLimit())
                    ? data.withMind(data.mind().spendPoint()).withTree(t.withCoreFlags(t.magicLimit(), t.magicMindful(), t.soulLimit(), t.bodyLimit(), true, t.bodySprint(), t.bodyJump(), t.bodyMining(), t.bodyCombat(), t.bodyHealth(), t.bodyDash()))
                    : null;
            case "body_sprint" -> (data.body().points() > 0 && t.bodyLimit() && t.bodySprint() < 3)
                    ? data.withBody(data.body().spendPoint()).withTree(t.withCoreFlags(t.magicLimit(), t.magicMindful(), t.soulLimit(), t.bodyLimit(), t.mindLimit(), t.bodySprint() + 1, t.bodyJump(), t.bodyMining(), t.bodyCombat(), t.bodyHealth(), t.bodyDash()))
                    : null;
            case "body_jump" -> (data.body().points() > 0 && t.bodyLimit() && t.bodyJump() < 3)
                    ? data.withBody(data.body().spendPoint()).withTree(t.withCoreFlags(t.magicLimit(), t.magicMindful(), t.soulLimit(), t.bodyLimit(), t.mindLimit(), t.bodySprint(), t.bodyJump() + 1, t.bodyMining(), t.bodyCombat(), t.bodyHealth(), t.bodyDash()))
                    : null;
            case "body_mining" -> (data.body().points() > 0 && t.bodyLimit() && t.bodyMining() < 3)
                    ? data.withBody(data.body().spendPoint()).withTree(t.withCoreFlags(t.magicLimit(), t.magicMindful(), t.soulLimit(), t.bodyLimit(), t.mindLimit(), t.bodySprint(), t.bodyJump(), t.bodyMining() + 1, t.bodyCombat(), t.bodyHealth(), t.bodyDash()))
                    : null;
            case "body_combat" -> (data.body().points() > 0 && t.bodyLimit() && t.bodyCombat() < 3)
                    ? data.withBody(data.body().spendPoint()).withTree(t.withCoreFlags(t.magicLimit(), t.magicMindful(), t.soulLimit(), t.bodyLimit(), t.mindLimit(), t.bodySprint(), t.bodyJump(), t.bodyMining(), t.bodyCombat() + 1, t.bodyHealth(), t.bodyDash()))
                    : null;
            case "body_health" -> (data.body().points() > 0 && t.bodyCombat() > 0 && t.bodyHealth() < 3)
                    ? data.withBody(data.body().spendPoint()).withTree(t.withCoreFlags(t.magicLimit(), t.magicMindful(), t.soulLimit(), t.bodyLimit(), t.mindLimit(), t.bodySprint(), t.bodyJump(), t.bodyMining(), t.bodyCombat(), t.bodyHealth() + 1, t.bodyDash()))
                    : null;
            case "body_dash" -> (data.body().points() > 0 && t.bodySprint() > 0 && !t.bodyDash())
                    ? data.withBody(data.body().spendPoint()).withTree(t.withCoreFlags(t.magicLimit(), t.magicMindful(), t.soulLimit(), t.bodyLimit(), t.mindLimit(), t.bodySprint(), t.bodyJump(), t.bodyMining(), t.bodyCombat(), t.bodyHealth(), true))
                    : null;
            case "body_wind_step" -> (data.body().points() > 0 && t.bodyDash() && t.bodyWindStep() < 2)
                    ? data.withBody(data.body().spendPoint()).withTree(t.withBodyNodeRank("body_wind_step", t.bodyWindStep() + 1))
                    : null;
            case "body_feather_landing" -> (data.body().points() > 0 && t.bodyJump() > 0 && t.bodyFeatherLanding() < 2)
                    ? data.withBody(data.body().spendPoint()).withTree(t.withBodyNodeRank("body_feather_landing", t.bodyFeatherLanding() + 1))
                    : null;
            case "body_second_wind" -> (data.body().points() > 0 && t.bodyFeatherLanding() > 0 && t.bodySecondWind() < 1)
                    ? data.withBody(data.body().spendPoint()).withTree(t.withBodyNodeRank("body_second_wind", 1))
                    : null;
            case "body_iron_skin" -> (data.body().points() > 0 && t.bodyMining() > 0 && t.bodyIronSkin() < 3)
                    ? data.withBody(data.body().spendPoint()).withTree(t.withBodyNodeRank("body_iron_skin", t.bodyIronSkin() + 1))
                    : null;
            case "body_titans_grip" -> (data.body().points() > 0 && t.bodyIronSkin() > 0 && t.bodyTitansGrip() < 2)
                    ? data.withBody(data.body().spendPoint()).withTree(t.withBodyNodeRank("body_titans_grip", t.bodyTitansGrip() + 1))
                    : null;
            case "body_bloodlust" -> (data.body().points() > 0 && t.bodyHealth() > 0 && t.bodyBloodlust() < 2)
                    ? data.withBody(data.body().spendPoint()).withTree(t.withBodyNodeRank("body_bloodlust", t.bodyBloodlust() + 1))
                    : null;
            default -> tryUpgradeMagicNode(data, perkId);
        };

        if (updated == null) {
            return;
        }
        sync(player, updated);
        applyBodyAttributes(player, updated);
        player.level().playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.25F);
    }

    private static LifeStatsData tryUpgradeMagicNode(LifeStatsData data, String perkId) {
        if (data.magic().points() <= 0 || !data.tree().magicMindful()) {
            return null;
        }
        SkillTreeData t = data.tree();
        if (t.magicNodeRank(perkId) > 0) {
            return null;
        }

        if (perkId.startsWith("magic_res_")) {
            return data.withMagic(data.magic().spendPoint()).withTree(t.withMagicNodeUnlocked(perkId));
        }

        if (!perkId.startsWith("ms_")) {
            return null;
        }
        String[] parts = perkId.substring(3).split("_");
        if (parts.length < 2 || parts.length > 3) {
            return null;
        }
        String school = parts[0];
        String tier = parts[1];
        if (!LifeStatsData.MAGIC_SCHOOLS.contains(school)) {
            return null;
        }

        boolean parentUnlocked;
        if (parts.length == 2) {
            parentUnlocked = switch (tier) {
                case "low" -> true;
                case "res1" -> t.magicNodeRank("ms_" + school + "_low") > 0;
                case "scholar" -> t.magicNodeRank("ms_" + school + "_res1") > 0;
                case "res2" -> t.magicNodeRank("ms_" + school + "_scholar") > 0;
                case "core" -> t.magicNodeRank("ms_" + school + "_res2") > 0;
                case "res3" -> t.magicNodeRank("ms_" + school + "_core") > 0;
                case "extreme" -> t.magicNodeRank("ms_" + school + "_res3") > 0;
                default -> false;
            };
        } else {
            String disc = parts[2];
            boolean validTier = tier.equals("low") || tier.equals("scholar") || tier.equals("core") || tier.equals("extreme");
            if (disc.equals("cspeed")) {
                parentUnlocked = validTier && t.magicNodeRank("ms_" + school + "_" + tier + "_circles") > 0;
            } else {
                boolean validDisc = disc.equals("verbal") || disc.equals("nonverbal") || disc.equals("circles")
                        || disc.equals("rituals") || disc.equals("invention");
                parentUnlocked = validTier && validDisc && t.magicNodeRank("ms_" + school + "_" + tier) > 0;
            }
        }

        if (!parentUnlocked) {
            return null;
        }
        return data.withMagic(data.magic().spendPoint()).withTree(t.withMagicNodeUnlocked(perkId));
    }

    public static void tryActivateBodyDash(ServerPlayer player) {
        LifeStatsData data = player.getData(ModAttachments.LIFE_STATS.get());
        if (!data.tree().bodyDash()) {
            return;
        }
        if (data.body().exhausted()) {
            player.displayClientMessage(Component.translatable("message.baseverse.body_exhausted_locked"), true);
            return;
        }

        long now = player.level().getGameTime();
        long last = DASH_COOLDOWN.getOrDefault(player.getUUID(), -100L);
        long cooldown = Math.max(30L, 60L - data.tree().bodyWindStep() * 9L);
        if (now - last < cooldown) {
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
            float cost = 28.0F * data.tree().sprintCostFactor();
            AspectStat body = data.body().addExhaustion(cost, data.bodyMaxExhaustion());
            if (body.exhausted()) {
                applyBodyExhaustionPenalty(player);
            }
            sync(player, data.withBody(body));
        }
    }

    public static void applyBodyAttributes(ServerPlayer player, LifeStatsData data) {
        SkillTreeData tree = data.tree();

        updateAttr(player, Attributes.MOVEMENT_SPEED, SPRINT_MOD_ID, tree.bodySprint() * 0.03, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        updateAttr(player, Attributes.WATER_MOVEMENT_EFFICIENCY, WATER_SPD_MOD_ID, tree.bodyWindStep() * 0.06, AttributeModifier.Operation.ADD_VALUE);
        updateAttr(player, Attributes.JUMP_STRENGTH, JUMP_MOD_ID, tree.bodyJump() * 0.04, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        updateAttr(player, Attributes.SAFE_FALL_DISTANCE, FALL_MOD_ID, tree.bodyJump() * 0.5 + tree.bodyFeatherLanding() * 1.5, AttributeModifier.Operation.ADD_VALUE);
        updateAttr(player, Attributes.BLOCK_BREAK_SPEED, MINING_MOD_ID, tree.bodyMining() * 0.07, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        updateAttr(player, Attributes.ARMOR, ARMOR_MOD_ID, tree.bodyIronSkin() * 1.0, AttributeModifier.Operation.ADD_VALUE);
        updateAttr(player, Attributes.ARMOR_TOUGHNESS, TOUGHNESS_MOD_ID, tree.bodyIronSkin() * 0.25, AttributeModifier.Operation.ADD_VALUE);
        updateAttr(player, Attributes.BLOCK_INTERACTION_RANGE, REACH_BLOCK_MOD_ID, tree.bodyTitansGrip() * 0.25, AttributeModifier.Operation.ADD_VALUE);
        updateAttr(player, Attributes.ENTITY_INTERACTION_RANGE, REACH_ENTITY_MOD_ID, tree.bodyTitansGrip() * 0.25, AttributeModifier.Operation.ADD_VALUE);
        updateAttr(player, Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_MOD_ID, tree.bodyTitansGrip() * 0.10, AttributeModifier.Operation.ADD_VALUE);
        updateAttr(player, Attributes.ATTACK_DAMAGE, COMBAT_DMG_MOD_ID, tree.bodyCombat() * 0.5, AttributeModifier.Operation.ADD_VALUE);
        updateAttr(player, Attributes.ATTACK_SPEED, COMBAT_SPD_MOD_ID, tree.bodyCombat() * 0.03, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        updateAttr(player, Attributes.MAX_HEALTH, HEALTH_MOD_ID, tree.bodyHealth() * 1.0, AttributeModifier.Operation.ADD_VALUE);

        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    private static void updateAttr(
            ServerPlayer player,
            net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr,
            ResourceLocation id,
            double amount,
            AttributeModifier.Operation op
    ) {
        AttributeInstance inst = player.getAttribute(attr);
        if (inst == null) {
            return;
        }
        inst.removeModifier(id);
        if (amount > 0.0) {
            inst.addPermanentModifier(new AttributeModifier(id, amount, op));
        }
    }

    private static LifeStatsData recordHeldHands(ServerPlayer player, LifeStatsData data) {
        LifeStatsData current = data;
        ItemStack main = player.getMainHandItem();
        if (!main.isEmpty()) {
            current = current.withHeldItem(BuiltInRegistries.ITEM.getKey(main.getItem()));
        }
        ItemStack off = player.getOffhandItem();
        if (!off.isEmpty()) {
            current = current.withHeldItem(BuiltInRegistries.ITEM.getKey(off.getItem()));
        }
        return current;
    }

    private static void applyBodyExhaustionPenalty(ServerPlayer player) {
        player.setSprinting(false);
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0, true, false));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0, true, false));
        player.displayClientMessage(Component.translatable("message.baseverse.body_exhausted_triggered"), true);
    }
}
