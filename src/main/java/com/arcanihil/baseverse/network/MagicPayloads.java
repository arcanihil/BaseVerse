package com.arcanihil.baseverse.network;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.client.MagicEssenceHudOverlay;
import com.arcanihil.baseverse.magic.MagicEssenceData;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Syncs MagicEssenceData to the client for HUD rendering.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID)
public class MagicPayloads {
    public record SyncMagicEssencePayload(MagicEssenceData data) implements CustomPacketPayload {
        public static final Type<SyncMagicEssencePayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "sync_magic_essence"));

        public static final StreamCodec<ByteBuf, SyncMagicEssencePayload> STREAM_CODEC = StreamCodec.composite(
                MagicEssenceData.STREAM_CODEC, SyncMagicEssencePayload::data,
                SyncMagicEssencePayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(
                SyncMagicEssencePayload.TYPE,
                SyncMagicEssencePayload.STREAM_CODEC,
                MagicEssenceHudOverlay::handleSync
        );
    }
}
