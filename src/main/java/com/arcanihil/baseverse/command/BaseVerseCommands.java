package com.arcanihil.baseverse.command;

import com.arcanihil.baseverse.BaseVerseConfig;
import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.ModGameRules;
import com.arcanihil.baseverse.block.foundation.FoundationCreationBlock;
import com.arcanihil.baseverse.path.PathManager;
import com.arcanihil.baseverse.path.StudyPath;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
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
        );
    }
}
