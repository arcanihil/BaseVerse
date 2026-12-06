package com.arcanihil.baseverse.stats;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.network.LifeStatsPayloads.SyncLifeStatsPayload;
import com.arcanihil.baseverse.path.ModAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Handles Body exhaustion/leveling from sprinting and jumping with diminishing returns,
 * passive exhaustion recovery, and Weakness/lockout penalties until full recovery.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID)
public class LifeStatsManager {
    public static void sync(ServerPlayer player, LifeStatsData data) {
        player.setData(ModAttachments.LIFE_STATS.get(), data);
        PacketDistributor.sendToPlayer(player, new SyncLifeStatsPayload(data));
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

        LifeStatsData.AspectStat body = data.body();
        LifeStatsData.AspectStat magic = data.magic();
        LifeStatsData.AspectStat soul = data.soul();
        LifeStatsData.AspectStat mind = data.mind();

        boolean wasBodyExhausted = body.exhausted();
        boolean wasMagicExhausted = magic.exhausted();
        boolean changed = false;

        if (wasBodyExhausted) {
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 30, 0, true, false));
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 0, true, false));
            body = body.recoverExhaustion(player.onGround() ? 1.0F : 0.4F);
            changed = true;
            if (!body.exhausted()) {
                player.displayClientMessage(Component.translatable("message.baseverse.body_recovered"), true);
            }
        } else if (player.isSprinting()) {
            body = body.addEarlyMethodXp(4).addExhaustion(1.5F);
            changed = true;
            if (body.exhausted()) {
                applyBodyExhaustionPenalty(player);
            }
        } else if (player.onGround() && body.exhaustion() > 0.0F) {
            body = body.recoverExhaustion(1.0F);
            changed = true;
        }

        if (wasMagicExhausted) {
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 30, 0, true, false));
            magic = magic.recoverExhaustion(0.9F);
            changed = true;
            if (!magic.exhausted()) {
                player.displayClientMessage(Component.translatable("message.baseverse.magic_recovered"), true);
            }
        } else if (magic.exhaustion() > 0.0F) {
            magic = magic.recoverExhaustion(0.9F);
            changed = true;
        }

        if (soul.exhaustion() > 0.0F) {
            soul = soul.recoverExhaustion(0.8F);
            changed = true;
        }
        if (mind.exhaustion() > 0.0F) {
            mind = mind.recoverExhaustion(0.8F);
            changed = true;
        }

        if (changed) {
            sync(player, new LifeStatsData(magic, soul, body, mind));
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
        LifeStatsData.AspectStat body = data.body().addEarlyMethodXp(6).addExhaustion(2.4F);
        if (body.exhausted()) {
            applyBodyExhaustionPenalty(player);
        }
        sync(player, data.withBody(body));
    }

    private static void applyBodyExhaustionPenalty(ServerPlayer player) {
        player.setSprinting(false);
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0, true, false));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0, true, false));
        player.displayClientMessage(Component.translatable("message.baseverse.body_exhausted_triggered"), true);
    }
}
