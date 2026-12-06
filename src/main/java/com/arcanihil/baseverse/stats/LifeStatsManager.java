package com.arcanihil.baseverse.stats;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.network.LifeStatsPayloads.SyncLifeStatsPayload;
import com.arcanihil.baseverse.path.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Handles Body exhaustion and leveling from sprinting/jumping,
 * as well as passive exhaustion recovery for all unlocked aspects.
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
        if (player.tickCount % 10 != 0 || player.isCreative() || player.isSpectator() || !player.isAlive()) {
            return;
        }

        LifeStatsData data = player.getData(ModAttachments.LIFE_STATS.get());
        LifeStatsData.AspectStat body = data.body();
        LifeStatsData.AspectStat magic = data.magic();
        LifeStatsData.AspectStat soul = data.soul();
        LifeStatsData.AspectStat mind = data.mind();

        boolean changed = false;

        if (player.isSprinting()) {
            body = body.addXp(2).addExhaustion(1.2F);
            changed = true;
        } else if (player.onGround() && body.exhaustion() > 0.0F) {
            body = body.recoverExhaustion(0.8F);
            changed = true;
        }

        if (magic.exhaustion() > 0.0F) {
            magic = magic.recoverExhaustion(0.6F);
            changed = true;
        }
        if (soul.exhaustion() > 0.0F) {
            soul = soul.recoverExhaustion(0.6F);
            changed = true;
        }
        if (mind.exhaustion() > 0.0F) {
            mind = mind.recoverExhaustion(0.6F);
            changed = true;
        }

        if (body.exhaustion() >= 95.0F) {
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 0, true, false));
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
        LifeStatsData.AspectStat body = data.body().addXp(3).addExhaustion(2.0F);
        sync(player, data.withBody(body));
    }
}
