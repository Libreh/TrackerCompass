package me.libreh.trackercompass;

import me.libreh.trackercompass.api.DimensionUtil;
import me.libreh.trackercompass.api.SelectedTargetPredicate;
import me.libreh.trackercompass.api.TargetPlaceholders;
import me.libreh.trackercompass.api.TrackerCompassEvents;
import me.libreh.trackercompass.api.TrackerCompassRegistry;
import me.libreh.trackercompass.api.TrackerCondition;
import me.libreh.trackercompass.api.TrackerTargetResolver;
import me.libreh.trackercompass.api.TrackerText;
import eu.pb4.placeholders.api.ServerPlaceholderContext;
import me.libreh.trackercompass.command.ToggleCommand;
import me.libreh.trackercompass.command.TrackerCompassCommand;
import me.libreh.trackercompass.compass.CompassActionBar;
import me.libreh.trackercompass.compass.CompassManager;
import me.libreh.trackercompass.compass.ManualTracker;
import me.libreh.trackercompass.compass.TrackerPlaceholders;
import me.libreh.trackercompass.compass.TrackerCompassItem;
import me.libreh.trackercompass.config.Config;
import me.libreh.trackercompass.config.ConfigManager;
import me.libreh.trackercompass.data.TrackerCompassSavedData;
import me.libreh.trackercompass.gui.TrackerCompassGui;
import me.libreh.trackercompass.integration.WorldResetIntegration;
import org.jspecify.annotations.Nullable;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class TrackerCompass implements ModInitializer {
	public static final String MOD_ID = "trackercompass";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private int tickCounter = 0;
    private static TrackerCompassSavedData data;
    private static CompassManager compassManager;
    private static CompassActionBar actionBar;
    private static final ManualTracker manualTracker = new ManualTracker();
    private static final Map<UUID, TrackerCondition> activeConditions = new HashMap<>();
    private static final Map<UUID, UUID> currentTargets = new HashMap<>();

	@Override
	public void onInitialize() {
        SelectedTargetPredicate.register();
        TargetPlaceholders.register();

        TrackerCompassRegistry.register(TrackerCompassItem::isTrackerCompass);
        TrackerCompassEvents.onHotbarSwitch(TrackerCompass::refreshActionBar);

        ServerLifecycleEvents.SERVER_STARTED.register(this::onServerStarted);
        ServerLifecycleEvents.SERVER_STOPPING.register(this::onServerStopping);
        ServerLevelEvents.LOAD.register(this::onWorldLoad);
        ServerTickEvents.END_SERVER_TICK.register(this::onServerTick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (compassManager != null) {
                compassManager.syncInventory(handler.player);
            }
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            if (compassManager != null && !alive) {
                compassManager.syncInventory(newPlayer);
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            if (actionBar != null) {
                actionBar.onPlayerDisconnect(handler.player);
            }
            activeConditions.remove(handler.player.getUUID());
            currentTargets.remove(handler.player.getUUID());
            manualTracker.remove(handler.player.getUUID());
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            TrackerCompassCommand.register(dispatcher);
            ToggleCommand.register(dispatcher);
        });

        UseItemCallback.EVENT.register(this::onItemUse);

        if (FabricLoader.getInstance().isModLoaded("worldreset")) {
            WorldResetIntegration.register();
        }
	}

    private void onServerStarted(MinecraftServer server) {
        ConfigManager.setLookup(server.registryAccess());
        if (!ConfigManager.load()) {
            throw new IllegalStateException("Invalid config/trackercompass.json, fix it or delete it to regenerate the defaults. See the error above for details");
        }

        data = TrackerCompassSavedData.get(server);
        compassManager = new CompassManager(data);
        actionBar = new CompassActionBar();

        LOGGER.info("TrackerCompass data loaded");
    }

    private void onServerStopping(MinecraftServer server) {
        if (data != null) {
            var overworld = server.getLevel(Level.OVERWORLD);
            if (overworld != null) {
                overworld.getDataStorage().saveAndJoin();
                LOGGER.info("TrackerCompass data saved");
            }
        }
    }

    private void onWorldLoad(MinecraftServer server, ServerLevel world) {
        if (DimensionUtil.resolve(world) == Level.OVERWORLD) {
            data = TrackerCompassSavedData.get(server);
            compassManager = new CompassManager(data);
            // Snapshots point into the old world, so everyone has to track again
            manualTracker.clear();
            LOGGER.info("TrackerCompass data reloaded after world load");
        }
    }

    private void onServerTick(MinecraftServer server) {
        if (++tickCounter < ConfigManager.config().compass.updateTicks) {
            return;
        }
        tickCounter = 0;

        boolean manual = ConfigManager.config().manualTracking.enabled;
        if (!manual) manualTracker.clear();

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            updatePosition(player);

            if (manual) {
                renderSnapshot(player, server);
                continue;
            }

            var resolveResult = resolveTarget(player, server);
            if (resolveResult.isPresent()) {
                var result = resolveResult.get();
                UUID targetUuid = result.targetUuid();
                TrackerCondition condition = result.activeCondition();
                activeConditions.put(player.getUUID(), condition);
                currentTargets.put(player.getUUID(), targetUuid);

                BlockPos targetPos = findTargetPos(targetUuid, player, server);
                compassManager.update(player, targetPos);
                actionBar.update(player, server, targetUuid, targetPos, actionbarText(condition));
            } else {
                activeConditions.remove(player.getUUID());
                currentTargets.remove(player.getUUID());
                compassManager.update(player, null);
                actionBar.update(player, server, null, null, null);
            }
        }

        data.markDirtyIfNeeded();
    }

    private static Optional<TrackerTargetResolver.ResolveResult> resolveTarget(ServerPlayer player, MinecraftServer server) {
        return TrackerTargetResolver.resolve(new TrackerTargetResolver.ResolveRequest(
            player,
            ConfigManager.config().conditions,
            server.getPlayerList().getPlayers(),
            data::getTargetPlayer,
            currentTargets.get(player.getUUID()),
            uuid -> findTargetPos(uuid, player, server) != null
        ));
    }

    private static void renderSnapshot(ServerPlayer player, MinecraftServer server) {
        ManualTracker.Snapshot snapshot = manualTracker.get(player);
        if (snapshot == null || !snapshot.dimension().equals(DimensionUtil.resolve(player))) return;
        compassManager.update(player, snapshot.targetPos());
        actionBar.update(player, server, snapshot.targetUuid(), snapshot.targetPos(), actionbarText(snapshot.condition()));
    }

    public static void refreshActionBar(ServerPlayer player) {
        if (actionBar == null || data == null) return;
        MinecraftServer server = ((ServerLevel) player.level()).getServer();
        if (ConfigManager.config().manualTracking.enabled) {
            renderSnapshot(player, server);
            return;
        }
        TrackerCondition condition = activeConditions.get(player.getUUID());
        UUID targetUuid = currentTargets.get(player.getUUID());
        BlockPos targetPos = targetUuid != null ? findTargetPos(targetUuid, player, server) : null;
        actionBar.update(player, server, targetUuid, targetPos, actionbarText(condition));
    }

    @Nullable
    private static String actionbarText(@Nullable TrackerCondition condition) {
        if (condition == null) return null;
        return condition.actionbarFormat() != null ? condition.actionbarFormat() : ConfigManager.config().actionbar.text;
    }

    private static BlockPos findTargetPos(UUID targetUuid, ServerPlayer observer, MinecraftServer server) {
        return TrackerTargetResolver.resolvePosition(observer, targetUuid, server, data.getPlayerDimensionPositions());
    }

    private void updatePosition(ServerPlayer player) {
        if (!player.isAlive()) {
            data.clearPlayerPositions(player.getUUID());
        } else {
            data.updatePlayerPosition(player.getUUID(), DimensionUtil.resolve(player), player.blockPosition());
        }
    }

    private InteractionResult onItemUse(Player player, Level level, InteractionHand hand) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }

        ItemStack stack = player.getItemInHand(hand);
        if (!TrackerCompassItem.isTrackerCompass(stack)) {
            return InteractionResult.PASS;
        }

        Config config = ConfigManager.config();
        if (config.manualTracking.enabled && !(serverPlayer.isShiftKeyDown() && config.gui.enabled)) {
            trackManually(serverPlayer, stack);
            return InteractionResult.SUCCESS;
        }

        if (config.gui.enabled) {
            new TrackerCompassGui(serverPlayer).open();
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.PASS;
    }

    private static void trackManually(ServerPlayer player, ItemStack stack) {
        if (data == null) return;
        MinecraftServer server = ((ServerLevel) player.level()).getServer();
        Config.ManualTracking settings = ConfigManager.config().manualTracking;
        long now = server.getTickCount();

        long remaining = manualTracker.remainingCooldown(player, now);
        if (remaining > 0) {
            if (manualTracker.shouldWarn(player)) {
                String seconds = String.valueOf((remaining + 19) / 20);
                sendMessage(player, TrackerText.of(settings.cooldownMessage).resolve(Map.of("seconds", Component.literal(seconds))));
            }
            return;
        }

        var resolveResult = resolveTarget(player, server);
        BlockPos targetPos = resolveResult.map(r -> findTargetPos(r.targetUuid(), player, server)).orElse(null);
        if (targetPos == null) {
            if (ConfigManager.config().gui.enabled) new TrackerCompassGui(player).open();
            return;
        }

        var result = resolveResult.get();
        manualTracker.track(player, new ManualTracker.Snapshot(result.targetUuid(), targetPos,
            DimensionUtil.resolve(player), result.activeCondition()), now, settings.cooldownTicks);
        if (settings.cooldownTicks > 0) {
            player.getCooldowns().addCooldown(stack, settings.cooldownTicks);
        }
        renderSnapshot(player, server);

        TrackerText message = TrackerText.of(settings.message);
        if (!message.isEmpty()) {
            ServerPlayer target = server.getPlayerList().getPlayer(result.targetUuid());
            Map<String, Component> placeholders = TrackerPlaceholders.build(player, target, targetPos, result.targetUuid(), server);
            ServerPlaceholderContext ctx = ServerPlaceholderContext.of(server);
            sendMessage(player, TargetPlaceholders.withTarget(target, () -> message.resolve(placeholders, ctx)));
        }
    }

    private static void sendMessage(ServerPlayer player, Component message) {
        if (!message.getString().isEmpty()) player.sendSystemMessage(message, false);
    }

    // New worlds reuse the old dimension keys, so old positions would still look valid. The tracked player stays picked
    public static void onWorldReset(MinecraftServer server) {
        if (data == null || compassManager == null) return;
        data.clearAllPlayerPositions();
        manualTracker.clear();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            compassManager.clearDirection(player);
        }
    }

    public static void syncCompass(ServerPlayer player) {
        if (compassManager != null) {
            compassManager.syncInventory(player);
        }
    }
}
