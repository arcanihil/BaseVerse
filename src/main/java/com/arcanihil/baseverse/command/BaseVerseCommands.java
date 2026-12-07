package com.arcanihil.baseverse.command;

import com.arcanihil.baseverse.BaseVerseConfig;
import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.ModGameRules;
import com.arcanihil.baseverse.block.foundation.FoundationCreationBlock;
import com.arcanihil.baseverse.path.PathManager;
import com.arcanihil.baseverse.path.StudyPath;
import com.arcanihil.baseverse.path.ModAttachments;
import com.arcanihil.baseverse.stats.LifeStatsData;
import com.arcanihil.baseverse.stats.LifeStatsManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Registers /baseverse commands for Creation spread and StudyPath management.
 */
@EventBusSubscriber(modid = BaseVerseMod.MOD_ID)
public class BaseVerseCommands {
    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("baseverse")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("creation")
                        .then(Commands.literal("stop")
                                .executes(ctx -> {
                                    BaseVerseConfig.CREATION_SPREAD_ENABLED.set(false);
                                    BaseVerseConfig.CREATION_SPREAD_ENABLED.save();
                                    ctx.getSource().getLevel().getGameRules().getRule(ModGameRules.CREATION_SPREAD)
                                            .set(false, ctx.getSource().getServer());
                                    ctx.getSource().sendSuccess(
                                            () -> Component.translatable("command.baseverse.creation.stopped"),
                                            true
                                    );
                                    return 1;
                                }))
                        .then(Commands.literal("start")
                                .executes(ctx -> {
                                    BaseVerseConfig.CREATION_SPREAD_ENABLED.set(true);
                                    BaseVerseConfig.CREATION_SPREAD_ENABLED.save();
                                    ctx.getSource().getLevel().getGameRules().getRule(ModGameRules.CREATION_SPREAD)
                                            .set(true, ctx.getSource().getServer());
                                    ctx.getSource().sendSuccess(
                                            () -> Component.translatable("command.baseverse.creation.started"),
                                            true
                                    );
                                    return 1;
                                }))
                        .then(Commands.literal("status")
                                .executes(ctx -> {
                                    boolean enabled = FoundationCreationBlock.isSpreadEnabled(ctx.getSource().getLevel());
                                    ctx.getSource().sendSuccess(
                                            () -> Component.translatable(enabled
                                                    ? "command.baseverse.creation.status.on"
                                                    : "command.baseverse.creation.status.off"),
                                            false
                                    );
                                    return enabled ? 1 : 0;
                                }))
                )
                .then(Commands.literal("path")
                        .then(Commands.literal("reset")
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    PathManager.setPath(player, StudyPath.NONE, false);
                                    ctx.getSource().sendSuccess(
                                            () -> Component.translatable("command.baseverse.path.reset"),
                                            true
                                    );
                                    return 1;
                                }))
                        .then(Commands.literal("status")
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    StudyPath path = PathManager.getPath(player);
                                    ctx.getSource().sendSuccess(
                                            () -> Component.translatable("command.baseverse.path.status", path.getDisplayName()),
                                            false
                                    );
                                    return 1;
                                }))
                )
                .then(Commands.literal("points")
                        .then(Commands.literal("give")
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1, 1000))
                                        .executes(ctx -> givePoints(
                                                ctx.getSource(),
                                                ctx.getSource().getPlayerOrException(),
                                                "all",
                                                IntegerArgumentType.getInteger(ctx, "amount")
                                        )))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, 1000))
                                                .executes(ctx -> givePoints(
                                                        ctx.getSource(),
                                                        EntityArgument.getPlayer(ctx, "player"),
                                                        "all",
                                                        IntegerArgumentType.getInteger(ctx, "amount")
                                                )))
                                        .then(Commands.argument("branch", StringArgumentType.word())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                        new String[]{"all", "body", "magic", "soul", "mind"}, builder))
                                                .then(Commands.argument("amount", IntegerArgumentType.integer(1, 1000))
                                                        .executes(ctx -> givePoints(
                                                                ctx.getSource(),
                                                                EntityArgument.getPlayer(ctx, "player"),
                                                                StringArgumentType.getString(ctx, "branch"),
                                                                IntegerArgumentType.getInteger(ctx, "amount")
                                                        )))))
                        )
                )
        );
    }

    private static int givePoints(CommandSourceStack source, ServerPlayer target, String branch, int amount) {
        String key = branch.toLowerCase();
        LifeStatsData data = target.getData(ModAttachments.LIFE_STATS.get());
        LifeStatsData updated = switch (key) {
            case "all" -> data
                    .withBody(data.body().addPoints(amount))
                    .withMagic(data.magic().addPoints(amount))
                    .withSoul(data.soul().addPoints(amount))
                    .withMind(data.mind().addPoints(amount));
            case "body" -> data.withBody(data.body().addPoints(amount));
            case "magic" -> data.withMagic(data.magic().addPoints(amount));
            case "soul" -> data.withSoul(data.soul().addPoints(amount));
            case "mind" -> data.withMind(data.mind().addPoints(amount));
            default -> null;
        };

        if (updated == null) {
            source.sendFailure(Component.translatable("command.baseverse.points.invalid_branch", branch));
            return 0;
        }

        LifeStatsManager.sync(target, updated);
        source.sendSuccess(
                () -> Component.translatable("command.baseverse.points.given", amount, key, target.getDisplayName()),
                true
        );
        return 1;
    }
}
