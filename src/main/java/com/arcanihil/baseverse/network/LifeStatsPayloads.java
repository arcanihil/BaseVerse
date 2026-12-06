package com.arcanihil.baseverse.network;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.client.LifeStatsHudOverlay;
import com.arcanihil.baseverse.stats.LifeStatsData;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Syncs all 4 LifeStatsData aspects to the client for HUD rendering.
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

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(
                SyncLifeStatsPayload.TYPE,
                SyncLifeStatsPayload.STREAM_CODEC,
                LifeStatsHudOverlay::handleSync
        );
    }
}
