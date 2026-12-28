package me.libreh.trackercompass.compass;

import me.libreh.trackercompass.api.DimensionUtil;
import me.libreh.trackercompass.api.DirectionArrow;
import me.libreh.trackercompass.api.PlayerDimensionPositions;
import me.libreh.trackercompass.api.TrackerText;
import me.libreh.trackercompass.config.ConfigManager;
import me.libreh.trackercompass.data.TrackerCompassSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class TrackerPlaceholders {
    public static Map<String, Component> build(ServerPlayer viewer, @Nullable ServerPlayer target, @Nullable BlockPos targetPos, UUID targetUuid, MinecraftServer server) {
        Map<String, Component> placeholders = new HashMap<>();

        boolean isOnline = target != null;
        String name;
        if (isOnline) {
            name = target.getName().getString();
        } else {
            name = server.services().nameToIdCache()
                    .get(targetUuid)
                    .map(NameAndId::name)
                    .orElse("Unknown");
        }

        placeholders.put("player", Component.literal(name));
        placeholders.put("offline", isOnline ? Component.empty() : TrackerText.of(ConfigManager.config().placeholders.offline).resolve(Map.of()));
        placeholders.put("online", isOnline ? Component.translatable("trackercompass.placeholder.online") : Component.empty());

        Component dimension = Component.empty();
        boolean sameDimension = isOnline && DimensionUtil.resolve(target).equals(DimensionUtil.resolve(viewer));
        if (isOnline && (!sameDimension || ConfigManager.config().placeholders.dimension.showSame)) {
            dimension = coloredDimension(DimensionUtil.resolve(target));
        } else if (!isOnline) {
            PlayerDimensionPositions positions = TrackerCompassSavedData.get(server).getPlayerDimensionPositions().get(targetUuid);
            if (positions != null) {
                ResourceKey<Level> lastDim = DimensionUtil.getLastKnownDimension(positions);
                if (lastDim != null && (!lastDim.equals(DimensionUtil.resolve(viewer)) || ConfigManager.config().placeholders.dimension.showSame)) {
                    dimension = coloredDimension(lastDim);
                }
            }
        }
        placeholders.put("dimension", dimension);

        int distance = 0;
        if (targetPos != null) {
            distance = (int) Math.sqrt(viewer.blockPosition().distSqr(targetPos));
        }
        placeholders.put("distance", Component.literal(String.valueOf(distance)));

        String arrow = "";
        if (targetPos != null) {
            arrow = DirectionArrow.calculate(viewer, targetPos);
        }
        placeholders.put("arrow", Component.literal(arrow));

        return placeholders;
    }

    private static Component coloredDimension(ResourceKey<Level> dimension) {
        String color = DimensionUtil.resolveDimensionColor(dimension, ConfigManager.config().placeholders.dimension.colors);
        Component name = switch (dimension.identifier().getPath()) {
            case "overworld" -> Component.translatable("trackercompass.dimension.overworld");
            case "the_nether", "nether" -> Component.translatable("trackercompass.dimension.nether");
            case "the_end" -> Component.translatable("trackercompass.dimension.end");
            default -> Component.literal(DimensionUtil.getDimensionName(dimension));
        };
        return TrackerText.of(color + "${name}").resolve(Map.of("name", name));
    }
}
