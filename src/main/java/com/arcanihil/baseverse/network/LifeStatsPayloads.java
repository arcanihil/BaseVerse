package com.arcanihil.baseverse.network;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.client.EnchantmentChoiceScreen;
import com.arcanihil.baseverse.client.LifeStatsHudOverlay;
import com.arcanihil.baseverse.magic.MagicTableBlockEntity;
import com.arcanihil.baseverse.stats.LifeStatsData;
import com.arcanihil.baseverse.stats.LifeStatsManager;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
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

import java.util.List;

/**
 * Network payloads for LifeStats sync, perk upgrades, active abilities, and Mindful Casting enchantment choice.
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

    public record EnchantmentOption(ResourceLocation id, Component name, int maxLevel, int weight) {
        public static final StreamCodec<RegistryFriendlyByteBuf, EnchantmentOption> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, EnchantmentOption::id,
                ComponentSerialization.STREAM_CODEC, EnchantmentOption::name,
                ByteBufCodecs.VAR_INT, EnchantmentOption::maxLevel,
                ByteBufCodecs.VAR_INT, EnchantmentOption::weight,
                EnchantmentOption::new
        );
    }

    public record OpenEnchantmentChoicePayload(
            BlockPos tablePos,
            int magicLevel,
            List<EnchantmentOption> options
    ) implements CustomPacketPayload {
        public static final Type<OpenEnchantmentChoicePayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "open_enchantment_choice"));

        public static final StreamCodec<RegistryFriendlyByteBuf, OpenEnchantmentChoicePayload> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, OpenEnchantmentChoicePayload::tablePos,
                ByteBufCodecs.VAR_INT, OpenEnchantmentChoicePayload::magicLevel,
                EnchantmentOption.STREAM_CODEC.apply(ByteBufCodecs.list()), OpenEnchantmentChoicePayload::options,
                OpenEnchantmentChoicePayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record ApplyChosenEnchantmentPayload(
            BlockPos tablePos,
            ResourceLocation enchantmentId,
            int level
    ) implements CustomPacketPayload {
        public static final Type<ApplyChosenEnchantmentPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "apply_chosen_enchantment"));

        public static final StreamCodec<ByteBuf, ApplyChosenEnchantmentPayload> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, ApplyChosenEnchantmentPayload::tablePos,
                ResourceLocation.STREAM_CODEC, ApplyChosenEnchantmentPayload::enchantmentId,
                ByteBufCodecs.VAR_INT, ApplyChosenEnchantmentPayload::level,
                ApplyChosenEnchantmentPayload::new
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
                SyncLifeStatsPayload.TYPE,
                SyncLifeStatsPayload.STREAM_CODEC,
                LifeStatsHudOverlay::handleSync
        );
        registrar.playToClient(
                OpenEnchantmentChoicePayload.TYPE,
                OpenEnchantmentChoicePayload.STREAM_CODEC,
                EnchantmentChoiceScreen::handleOpen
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
        registrar.playToServer(
                ApplyChosenEnchantmentPayload.TYPE,
                ApplyChosenEnchantmentPayload.STREAM_CODEC,
                LifeStatsPayloads::handleApplyChosenEnchantment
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

    private static void handleApplyChosenEnchantment(ApplyChosenEnchantmentPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && player.level().getBlockEntity(payload.tablePos()) instanceof MagicTableBlockEntity be) {
                if (player.distanceToSqr(payload.tablePos().getX() + 0.5, payload.tablePos().getY() + 0.5, payload.tablePos().getZ() + 0.5) <= 64.0) {
                    be.applyChosenEnchantment(player, payload.enchantmentId(), payload.level());
                }
            }
        });
    }
}
