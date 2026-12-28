package me.libreh.trackercompass.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import me.libreh.trackercompass.TrackerCompass;
import me.libreh.trackercompass.config.ConfigManager;
import me.libreh.trackercompass.data.TrackerCompassSavedData;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;
import java.util.UUID;

public class ToggleCommand {
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        for (String name : new String[]{"tracker", "compass", "hunt"}) {
            dispatcher.register(Commands.literal(name)
                    .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath("trackercompass", "tracker"), true))
                    .executes(ToggleCommand::toggleCompass)
                    .then(Commands.argument("player", EntityArgument.player())
                            .executes(ToggleCommand::trackPlayer)));
        }
    }

    public static int toggleCompass(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();

        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.translatable("trackercompass.command.only_players"));
            return 0;
        }

        TrackerCompassSavedData data = TrackerCompassSavedData.get(source.getServer());
        UUID playerId = player.getUUID();

        boolean enabled = !Objects.requireNonNullElse(data.getPlayerCompassToggle(playerId),
                ConfigManager.config().compass.giveByDefault);

        data.setPlayerCompassToggle(playerId, enabled);
        TrackerCompass.syncCompass(player);

        source.sendSuccess(() -> Component.translatable(enabled
                ? "trackercompass.command.enabled"
                : "trackercompass.command.disabled")
                .withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED), false);

        return 1;
    }

    public static int trackPlayer(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();

        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.translatable("trackercompass.command.only_players"));
            return 0;
        }

        ServerPlayer target = EntityArgument.getPlayer(context, "player");

        if (target.getUUID().equals(player.getUUID())) {
            source.sendFailure(Component.translatable("trackercompass.command.self"));
            return 0;
        }

        TrackerCompassSavedData data = TrackerCompassSavedData.get(source.getServer());
        UUID playerId = player.getUUID();

        data.setTargetPlayer(playerId, target.getUUID());

        boolean compassEnabled = Objects.requireNonNullElse(data.getPlayerCompassToggle(playerId),
                ConfigManager.config().compass.giveByDefault);
        if (!compassEnabled) {
            data.setPlayerCompassToggle(playerId, true);
            TrackerCompass.syncCompass(player);
        }

        String targetName = target.getName().getString();
        source.sendSuccess(() -> Component.translatable("trackercompass.command.tracking", targetName).withStyle(ChatFormatting.YELLOW), false);

        return 1;
    }
}
