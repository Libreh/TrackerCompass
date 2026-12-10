package me.libreh.trackercompass.compass;

import me.libreh.trackercompass.api.TrackerCondition;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class ManualTracker {
    public record Snapshot(UUID targetUuid, BlockPos targetPos, ResourceKey<Level> dimension, TrackerCondition condition) {}

    private final Map<UUID, Snapshot> snapshots = new HashMap<>();
    private final Map<UUID, Long> cooldownEnds = new HashMap<>();
    private final Set<UUID> warned = new HashSet<>();

    @Nullable
    public Snapshot get(ServerPlayer player) {
        return snapshots.get(player.getUUID());
    }

    public void track(ServerPlayer player, Snapshot snapshot, long now, int cooldownTicks) {
        snapshots.put(player.getUUID(), snapshot);
        cooldownEnds.put(player.getUUID(), now + cooldownTicks);
        warned.remove(player.getUUID());
    }

    public long remainingCooldown(ServerPlayer player, long now) {
        Long end = cooldownEnds.get(player.getUUID());
        return end != null ? Math.max(0, end - now) : 0;
    }

    public boolean shouldWarn(ServerPlayer player) {
        return warned.add(player.getUUID());
    }

    public void remove(UUID uuid) {
        snapshots.remove(uuid);
        cooldownEnds.remove(uuid);
        warned.remove(uuid);
    }

    public void clear() {
        snapshots.clear();
        cooldownEnds.clear();
        warned.clear();
    }
}
