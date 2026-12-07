package com.arcanihil.baseverse.network;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.client.HighMagicCircleScreen;
import com.arcanihil.baseverse.client.HighMagicClientRenderer;
import com.arcanihil.baseverse.magic.high.HighMagicCircleBlockEntity;
import com.arcanihil.baseverse.magic.high.NonVerbalMagicManager;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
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

    public record BindNumpadSpellPayload(int slot, String spellId) implements CustomPacketPayload {
        public static final Type<BindNumpadSpellPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "bind_numpad_spell"));

        public static final StreamCodec<ByteBuf, BindNumpadSpellPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, BindNumpadSpellPayload::slot,
                ByteBufCodecs.STRING_UTF8, BindNumpadSpellPayload::spellId,
                BindNumpadSpellPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record CastNonVerbalSpellPayload(int slot) implements CustomPacketPayload {
        public static final Type<CastNonVerbalSpellPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "cast_nonverbal_spell"));

        public static final StreamCodec<ByteBuf, CastNonVerbalSpellPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, CastNonVerbalSpellPayload::slot,
                CastNonVerbalSpellPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record OpenCircleGuiPayload(
            BlockPos pos,
            int tier,
            ItemStack targetItem,
            int progress,
            int totalTime,
            boolean crafting
    ) implements CustomPacketPayload {
        public static final Type<OpenCircleGuiPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "open_circle_gui"));

        public static final StreamCodec<RegistryFriendlyByteBuf, OpenCircleGuiPayload> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, OpenCircleGuiPayload::pos,
                ByteBufCodecs.VAR_INT, OpenCircleGuiPayload::tier,
                ItemStack.OPTIONAL_STREAM_CODEC, OpenCircleGuiPayload::targetItem,
                ByteBufCodecs.VAR_INT, OpenCircleGuiPayload::progress,
                ByteBufCodecs.VAR_INT, OpenCircleGuiPayload::totalTime,
                ByteBufCodecs.BOOL, OpenCircleGuiPayload::crafting,
                OpenCircleGuiPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record StartCircleCraftPayload(BlockPos pos, ResourceLocation itemId) implements CustomPacketPayload {
        public static final Type<StartCircleCraftPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "start_circle_craft"));

        public static final StreamCodec<ByteBuf, StartCircleCraftPayload> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, StartCircleCraftPayload::pos,
                ResourceLocation.STREAM_CODEC, StartCircleCraftPayload::itemId,
                StartCircleCraftPayload::new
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
        registrar.playToClient(
                OpenCircleGuiPayload.TYPE,
                OpenCircleGuiPayload.STREAM_CODEC,
                HighMagicCircleScreen::handleOpen
        );
        registrar.playToServer(
                BindNumpadSpellPayload.TYPE,
                BindNumpadSpellPayload.STREAM_CODEC,
                HighMagicPayloads::handleBindNumpad
        );
        registrar.playToServer(
                CastNonVerbalSpellPayload.TYPE,
                CastNonVerbalSpellPayload.STREAM_CODEC,
                HighMagicPayloads::handleCastNonVerbal
        );
        registrar.playToServer(
                StartCircleCraftPayload.TYPE,
                StartCircleCraftPayload.STREAM_CODEC,
                HighMagicPayloads::handleStartCircleCraft
        );
    }

    private static void handleStartCircleCraft(StartCircleCraftPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player
                    && player.level().getBlockEntity(payload.pos()) instanceof HighMagicCircleBlockEntity be) {
                if (player.distanceToSqr(payload.pos().getX() + 0.5, payload.pos().getY() + 0.5, payload.pos().getZ() + 0.5) <= 64.0) {
                    be.startCraft(player, payload.itemId());
                }
            }
        });
    }

    private static void handleBindNumpad(BindNumpadSpellPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                NonVerbalMagicManager.bindSpell(player, payload.slot(), payload.spellId());
            }
        });
    }

    private static void handleCastNonVerbal(CastNonVerbalSpellPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                NonVerbalMagicManager.castSlot(player, payload.slot());
            }
        });
    }
}
