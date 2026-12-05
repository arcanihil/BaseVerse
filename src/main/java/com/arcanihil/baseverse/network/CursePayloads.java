package com.arcanihil.baseverse.network;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.client.CurseClientHandler;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Network payload syncing active Foundation death-curse animations to clients.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID)
public class CursePayloads {
    public record CurseSyncPayload(int entityId, int foundationOrdinal, int tick, int duration) implements CustomPacketPayload {
        public static final Type<CurseSyncPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "curse_sync"));

        public static final StreamCodec<ByteBuf, CurseSyncPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, CurseSyncPayload::entityId,
                ByteBufCodecs.VAR_INT, CurseSyncPayload::foundationOrdinal,
                ByteBufCodecs.VAR_INT, CurseSyncPayload::tick,
                ByteBufCodecs.VAR_INT, CurseSyncPayload::duration,
                CurseSyncPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(
                CurseSyncPayload.TYPE,
                CurseSyncPayload.STREAM_CODEC,
                CurseClientHandler::handleCurseSync
        );
    }
}
