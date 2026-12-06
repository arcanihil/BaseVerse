package com.arcanihil.baseverse.network;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.client.HighMagicClientRenderer;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Syncs cinematic High Magic verbal spellcasting, launch trajectory, and impact bursts to clients.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID)
public class HighMagicPayloads {
    public record HighMagicCastPayload(
            int castId,
            int casterId,
            int elementOrdinal,
            double x,
            double y,
            double z,
            int castTicks,
            int totalTicks
    ) implements CustomPacketPayload {
        public static final Type<HighMagicCastPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "high_magic_cast"));

        public static final StreamCodec<ByteBuf, HighMagicCastPayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public HighMagicCastPayload decode(ByteBuf buf) {
                return new HighMagicCastPayload(
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        buf.readDouble(),
                        buf.readDouble(),
                        buf.readDouble(),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf)
                );
            }

            @Override
            public void encode(ByteBuf buf, HighMagicCastPayload val) {
                ByteBufCodecs.VAR_INT.encode(buf, val.castId());
                ByteBufCodecs.VAR_INT.encode(buf, val.casterId());
                ByteBufCodecs.VAR_INT.encode(buf, val.elementOrdinal());
                buf.writeDouble(val.x());
                buf.writeDouble(val.y());
                buf.writeDouble(val.z());
                ByteBufCodecs.VAR_INT.encode(buf, val.castTicks());
                ByteBufCodecs.VAR_INT.encode(buf, val.totalTicks());
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record HighMagicLaunchPayload(
            int castId,
            double x,
            double y,
            double z,
            double vx,
            double vy,
            double vz
    ) implements CustomPacketPayload {
        public static final Type<HighMagicLaunchPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "high_magic_launch"));

        public static final StreamCodec<ByteBuf, HighMagicLaunchPayload> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public HighMagicLaunchPayload decode(ByteBuf buf) {
                return new HighMagicLaunchPayload(
                        ByteBufCodecs.VAR_INT.decode(buf),
                        buf.readDouble(),
                        buf.readDouble(),
                        buf.readDouble(),
                        buf.readDouble(),
                        buf.readDouble(),
                        buf.readDouble()
                );
            }

            @Override
            public void encode(ByteBuf buf, HighMagicLaunchPayload val) {
                ByteBufCodecs.VAR_INT.encode(buf, val.castId());
                buf.writeDouble(val.x());
                buf.writeDouble(val.y());
                buf.writeDouble(val.z());
                buf.writeDouble(val.vx());
                buf.writeDouble(val.vy());
                buf.writeDouble(val.vz());
            }
        };

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record HighMagicImpactPayload(int castId) implements CustomPacketPayload {
        public static final Type<HighMagicImpactPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "high_magic_impact"));

        public static final StreamCodec<ByteBuf, HighMagicImpactPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, HighMagicImpactPayload::castId,
                HighMagicImpactPayload::new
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
                HighMagicCastPayload.TYPE,
                HighMagicCastPayload.STREAM_CODEC,
                HighMagicClientRenderer::handleCastPacket
        );
        registrar.playToClient(
                HighMagicLaunchPayload.TYPE,
                HighMagicLaunchPayload.STREAM_CODEC,
                HighMagicClientRenderer::handleLaunchPacket
        );
        registrar.playToClient(
                HighMagicImpactPayload.TYPE,
                HighMagicImpactPayload.STREAM_CODEC,
                HighMagicClientRenderer::handleImpactPacket
        );
    }
}
