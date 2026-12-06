package com.arcanihil.baseverse.network;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.client.LifeStatsHudOverlay;
import com.arcanihil.baseverse.stats.LifeStatsData;
import com.arcanihil.baseverse.stats.LifeStatsManager;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Network payloads for LifeStats sync, perk upgrades, and active abilities.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID)
public class LifeStatsPayloads {
    public record SyncLifeStatsPayload(LifeStatsData data) implements CustomPacketPayload {
        public static final Type<SyncLifeStatsPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "sync_life_stats"));

        public static final StreamCodec<ByteBuf, SyncLifeStatsPayload> STREAM_CODEC = StreamCodec.composite(
                LifeStatsData.STREAM_CODEC, SyncLifeStatsPayload::data,
                SyncLifeStatsPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record UpgradeBodyPerkPayload(String perkId) implements CustomPacketPayload {
        public static final Type<UpgradeBodyPerkPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "upgrade_body_perk"));

        public static final StreamCodec<ByteBuf, UpgradeBodyPerkPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, UpgradeBodyPerkPayload::perkId,
                UpgradeBodyPerkPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record ActivateBodyDashPayload() implements CustomPacketPayload {
        public static final Type<ActivateBodyDashPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "activate_body_dash"));

        public static final StreamCodec<ByteBuf, ActivateBodyDashPayload> STREAM_CODEC =
                StreamCodec.unit(new ActivateBodyDashPayload());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(
                SyncLifeStatsPayload.TYPE,
                SyncLifeStatsPayload.STREAM_CODEC,
                LifeStatsHudOverlay::handleSync
        );
        registrar.playToServer(
                UpgradeBodyPerkPayload.TYPE,
                UpgradeBodyPerkPayload.STREAM_CODEC,
                LifeStatsPayloads::handleUpgradeBodyPerk
        );
        registrar.playToServer(
                ActivateBodyDashPayload.TYPE,
                ActivateBodyDashPayload.STREAM_CODEC,
                LifeStatsPayloads::handleActivateBodyDash
        );
    }

    private static void handleUpgradeBodyPerk(UpgradeBodyPerkPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                LifeStatsManager.tryUpgradeBodyPerk(player, payload.perkId());
            }
        });
    }

    private static void handleActivateBodyDash(ActivateBodyDashPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                LifeStatsManager.tryActivateBodyDash(player);
            }
        });
    }
}
