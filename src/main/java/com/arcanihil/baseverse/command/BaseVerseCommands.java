package com.arcanihil.baseverse.command;

import com.arcanihil.baseverse.BaseVerseMod;
import com.arcanihil.baseverse.block.foundation.FoundationCreationBlock;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Registers /baseverse commands, including stopping/starting Creation spread.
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
                                    FoundationCreationBlock.setSpreadEnabled(false);
                                    ctx.getSource().sendSuccess(
                                            () -> Component.translatable("command.baseverse.creation.stopped"),
                                            true
                                    );
                                    return 1;
                                }))
                        .then(Commands.literal("start")
                                .executes(ctx -> {
                                    FoundationCreationBlock.setSpreadEnabled(true);
                                    ctx.getSource().sendSuccess(
                                            () -> Component.translatable("command.baseverse.creation.started"),
                                            true
                                    );
                                    return 1;
                                }))
                        .then(Commands.literal("status")
                                .executes(ctx -> {
                                    boolean enabled = FoundationCreationBlock.isSpreadEnabled();
                                    ctx.getSource().sendSuccess(
                                            () -> Component.translatable(enabled
                                                    ? "command.baseverse.creation.status.on"
                                                    : "command.baseverse.creation.status.off"),
                                            false
                                    );
                                    return enabled ? 1 : 0;
                                }))
                )
        );
    }
}
