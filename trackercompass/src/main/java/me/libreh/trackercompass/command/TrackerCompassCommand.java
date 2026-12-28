package me.libreh.trackercompass.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import me.libreh.trackercompass.config.ConfigManager;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.PermissionLevel;

public class TrackerCompassCommand {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("trackercompass")
                .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath("trackercompass", "tracker"), true))
                .executes(ToggleCommand::toggleCompass)
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(ToggleCommand::trackPlayer))
                .then(Commands.literal("reload")
                        .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath("trackercompass", "reload"), PermissionLevel.ADMINS))
                        .executes(TrackerCompassCommand::reloadConfig)
                )
        );
    }

    private static int reloadConfig(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();

        if (!ConfigManager.load()) {
            source.sendFailure(Component.translatable("trackercompass.config.reload_failed"));
            return 0;
        }

        source.sendSuccess(() -> Component.translatable("trackercompass.config.reloaded").withStyle(ChatFormatting.GREEN), true);
        return 1;
    }
}
