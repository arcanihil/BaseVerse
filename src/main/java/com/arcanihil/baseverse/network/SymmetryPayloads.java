package com.arcanihil.baseverse.network;

import com.arcanihil.baseverse.BaseVerseMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.List;

/**
 * Network payloads for reading and updating GameRules from the Symmetry Foundation block.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID)
public class SymmetryPayloads {
    public record RuleEntry(String name, boolean isBoolean, boolean boolValue, int intValue) {
        public static final StreamCodec<ByteBuf, RuleEntry> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, RuleEntry::name,
                ByteBufCodecs.BOOL, RuleEntry::isBoolean,
                ByteBufCodecs.BOOL, RuleEntry::boolValue,
                ByteBufCodecs.VAR_INT, RuleEntry::intValue,
                RuleEntry::new
        );
    }

    public record OpenSymmetryScreenPayload(List<RuleEntry> rules) implements CustomPacketPayload {
        public static final Type<OpenSymmetryScreenPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "open_symmetry_screen"));

        public static final StreamCodec<ByteBuf, OpenSymmetryScreenPayload> STREAM_CODEC = StreamCodec.composite(
                RuleEntry.STREAM_CODEC.apply(ByteBufCodecs.list()), OpenSymmetryScreenPayload::rules,
                OpenSymmetryScreenPayload::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record UpdateGameRulePayload(RuleEntry entry) implements CustomPacketPayload {
        public static final Type<UpdateGameRulePayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(BaseVerseMod.MOD_ID, "update_gamerule"));

        public static final StreamCodec<ByteBuf, UpdateGameRulePayload> STREAM_CODEC = StreamCodec.composite(
                RuleEntry.STREAM_CODEC, UpdateGameRulePayload::entry,
                UpdateGameRulePayload::new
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
                OpenSymmetryScreenPayload.TYPE,
                OpenSymmetryScreenPayload.STREAM_CODEC,
                SymmetryClientHandler::handleOpenScreen
        );
        registrar.playToServer(
                UpdateGameRulePayload.TYPE,
                UpdateGameRulePayload.STREAM_CODEC,
                SymmetryPayloads::handleUpdateRuleOnServer
        );
    }

    private static void handleUpdateRuleOnServer(UpdateGameRulePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() == null || context.player().getServer() == null) {
                return;
            }
            MinecraftServer server = context.player().getServer();
            GameRules gameRules = server.getGameRules();
            RuleEntry entry = payload.entry();

            GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
                @Override
                public void visitBoolean(GameRules.Key<GameRules.BooleanValue> key, GameRules.Type<GameRules.BooleanValue> type) {
                    if (entry.isBoolean() && key.getId().equals(entry.name())) {
                        gameRules.getRule(key).set(entry.boolValue(), server);
                    }
                }

                @Override
                public void visitInteger(GameRules.Key<GameRules.IntegerValue> key, GameRules.Type<GameRules.IntegerValue> type) {
                    if (!entry.isBoolean() && key.getId().equals(entry.name())) {
                        gameRules.getRule(key).set(entry.intValue(), server);
                    }
                }
            });
        });
    }

    public static List<RuleEntry> collectRules(GameRules gameRules) {
        List<RuleEntry> entries = new ArrayList<>();
        GameRules.visitGameRuleTypes(new GameRules.GameRuleTypeVisitor() {
            @Override
            public void visitBoolean(GameRules.Key<GameRules.BooleanValue> key, GameRules.Type<GameRules.BooleanValue> type) {
                entries.add(new RuleEntry(key.getId(), true, gameRules.getBoolean(key), 0));
            }

            @Override
            public void visitInteger(GameRules.Key<GameRules.IntegerValue> key, GameRules.Type<GameRules.IntegerValue> type) {
                entries.add(new RuleEntry(key.getId(), false, false, gameRules.getInt(key)));
            }
        });
        return entries;
    }
}
