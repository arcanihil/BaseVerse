package com.arcanihil.baseverse.network;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.client.PathClientHandler;
import com.arcanihil.baseverse.path.PathManager;
import com.arcanihil.baseverse.path.StudyPath;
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
 * Network payloads for syncing and selecting the player's StudyPath.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID)
public class PathPayloads {
    public record SyncPathPayload(int pathOrdinal) implements CustomPacketPayload {
        public static final Type<SyncPathPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "sync_path"));

        public static final StreamCodec<ByteBuf, SyncPathPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SyncPathPayload::pathOrdinal,
                SyncPathPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record SelectPathPayload(int pathOrdinal) implements CustomPacketPayload {
        public static final Type<SelectPathPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "select_path"));

        public static final StreamCodec<ByteBuf, SelectPathPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SelectPathPayload::pathOrdinal,
                SelectPathPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(
                SyncPathPayload.TYPE,
                SyncPathPayload.STREAM_CODEC,
                PathClientHandler::handleSyncPath
        );
        registrar.playToServer(
                SelectPathPayload.TYPE,
                SelectPathPayload.STREAM_CODEC,
                PathPayloads::handleSelectOnServer
        );
    }

    private static void handleSelectOnServer(SelectPathPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            StudyPath[] values = StudyPath.values();
            if (payload.pathOrdinal() <= 0 || payload.pathOrdinal() >= values.length) {
                return;
            }
            if (PathManager.getPath(player) != StudyPath.NONE) {
                return;
            }
            PathManager.setPath(player, values[payload.pathOrdinal()], true);
        });
    }
}
