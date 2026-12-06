package com.arcanihil.baseverse.magic.high;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.ModItems;
import com.arcanihil.baseverse.network.HighMagicPayloads.HighMagicCastPayload;
import com.arcanihil.baseverse.path.ModAttachments;
import com.arcanihil.baseverse.path.StudyPath;
import com.arcanihil.baseverse.stats.LifeStatsData;
import com.arcanihil.baseverse.stats.LifeStatsManager;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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

/**
 * Handles Verbal High Magic incantations spoken in chat ("шар воды", "шар огня", "шар земли")
 * and drives the server-side summoning ritual & elemental orb particle lifecycle.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID)
public class HighMagicManager {
    public enum OrbElement {
        WATER(new DustParticleOptions(new Vector3f(0.10F, 0.65F, 0.98F), 1.4F), ParticleTypes.SPLASH),
        FIRE(new DustParticleOptions(new Vector3f(0.98F, 0.42F, 0.08F), 1.4F), ParticleTypes.FLAME),
        EARTH(new DustParticleOptions(new Vector3f(0.22F, 0.78F, 0.35F), 1.4F), ParticleTypes.HAPPY_VILLAGER);

        public final DustParticleOptions dust;
        public final ParticleOptions ambient;

        OrbElement(DustParticleOptions dust, ParticleOptions ambient) {
            this.dust = dust;
            this.ambient = ambient;
        }
    }

    private static class ActiveOrbCast {
        final ServerLevel level;
        final OrbElement element;
        final Vec3 pos;
        final int castTicks;
        final int totalTicks;
        int age = 0;

        ActiveOrbCast(ServerLevel level, OrbElement element, Vec3 pos, int castTicks, int totalTicks) {
            this.level = level;
            this.element = element;
            this.pos = pos;
            this.castTicks = castTicks;
            this.totalTicks = totalTicks;
        }
    }

    private static final List<ActiveOrbCast> ACTIVE_CASTS = new ArrayList<>();

    @SubscribeEvent
    public static void onServerChat(ServerChatEvent event) {
        ServerPlayer player = event.getPlayer();
        String msg = event.getRawText().trim().toLowerCase(Locale.ROOT);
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
        if (!hasHighCatalyst(player)) {
            player.displayClientMessage(Component.translatable("message.baseverse.high_magic_need_catalyst"), true);
            return;
        }
        if (stats.magic().exhausted()) {
            player.displayClientMessage(Component.translatable("message.baseverse.magic_exhausted_locked"), true);
            return;
        }

        LifeStatsData.AspectStat updatedMagic = stats.magic()
                .addXp(15)
                .addExhaustion(18.0F, stats.magicMaxExhaustion());
        LifeStatsManager.sync(player, stats.withMagic(updatedMagic));
        if (updatedMagic.exhausted()) {
            player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0, true, false));
            player.displayClientMessage(Component.translatable("message.baseverse.magic_exhausted_triggered"), true);
        }

        Vec3 orbPos = player.getEyePosition().add(player.getLookAngle().scale(2.3));
        int castTicks = 24;
        int totalTicks = 184;

        ACTIVE_CASTS.add(new ActiveOrbCast(player.serverLevel(), element, orbPos, castTicks, totalTicks));
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new HighMagicCastPayload(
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

            if (t < cast.castTicks) {
                // Converging spiral ritual particles
                double progress = t / (double) cast.castTicks;
                double radius = 1.6 * (1.0 - progress) + 0.15;
                for (int k = 0; k < 3; k++) {
                    double angle = t * 0.45 + k * (Math.PI * 2.0 / 3.0);
                    double px = cast.pos.x + Math.cos(angle) * radius;
                    double py = cast.pos.y + Math.sin(t * 0.35 + k) * 0.35 * (1.0 - progress);
                    double pz = cast.pos.z + Math.sin(angle) * radius;
                    cast.level.sendParticles(cast.element.dust, px, py, pz, 1, 0.02, 0.02, 0.02, 0.0);
                }
                if (t % 2 == 0) {
                    cast.level.sendParticles(ParticleTypes.END_ROD, cast.pos.x, cast.pos.y, cast.pos.z, 1, 0.25, 0.25, 0.25, 0.02);
                }
                if (t == 0 || t == 8 || t == 16) {
                    cast.level.playSound(null, cast.pos.x, cast.pos.y, cast.pos.z,
                            SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 0.85F + (float) progress * 0.65F);
                }
            } else if (t == cast.castTicks) {
                // Materialization burst
                cast.level.sendParticles(ParticleTypes.FLASH, cast.pos.x, cast.pos.y, cast.pos.z, 1, 0, 0, 0, 0);
                cast.level.sendParticles(cast.element.dust, cast.pos.x, cast.pos.y, cast.pos.z, 28, 0.35, 0.35, 0.35, 0.12);
                cast.level.sendParticles(ParticleTypes.END_ROD, cast.pos.x, cast.pos.y, cast.pos.z, 18, 0.3, 0.3, 0.3, 0.10);
                cast.level.playSound(null, cast.pos.x, cast.pos.y, cast.pos.z,
                        SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.9F, 1.25F);
            } else if (t % 3 == 0) {
                // Hovering orb ambient aura
                cast.level.sendParticles(cast.element.ambient, cast.pos.x, cast.pos.y, cast.pos.z, 2, 0.25, 0.25, 0.25, 0.02);
                cast.level.sendParticles(cast.element.dust, cast.pos.x, cast.pos.y, cast.pos.z, 2, 0.22, 0.22, 0.22, 0.0);
            }

            if (cast.age >= cast.totalTicks) {
                it.remove();
            }
        }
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
