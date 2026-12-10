package me.libreh.trackercompass.api;

import eu.pb4.predicate.api.PredicateContext;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

public final class TrackerTargetResolver {
    private TrackerTargetResolver() {}

    public record ResolveRequest(
        ServerPlayer observer,
        List<TrackerCondition> conditions,
        Collection<ServerPlayer> candidatePool,
        Function<UUID, UUID> pinnedTargetLookup,
        @Nullable UUID previousTarget,
        @Nullable Predicate<UUID> pinnedFallback
    ) {
        public ResolveRequest(ServerPlayer observer, List<TrackerCondition> conditions,
                              Collection<ServerPlayer> candidatePool, Function<UUID, UUID> pinnedTargetLookup) {
            this(observer, conditions, candidatePool, pinnedTargetLookup, null, null);
        }
    }

    // target is null when the selected target won through pinnedFallback
    public record ResolveResult(
        UUID targetUuid,
        @Nullable ServerPlayer target,
        TrackerCondition activeCondition
    ) {}

    public static Optional<ResolveResult> resolve(ResolveRequest request) {
        return ScopedValue.where(SelectedTargetPredicate.REQUEST, request).call(() -> {
            for (TrackerCondition condition : request.conditions()) {
                ServerPlayer target = pick(request, Objects.requireNonNullElse(condition.sort(), TrackerSort.NEAREST),
                    matchCandidates(request, condition));
                if (target != null) {
                    return Optional.of(new ResolveResult(target.getUUID(), target, condition));
                }
                UUID fallback = pinnedFallback(request, condition);
                if (fallback != null) {
                    return Optional.of(new ResolveResult(fallback, null, condition));
                }
            }
            return Optional.<ResolveResult>empty();
        });
    }

    @Nullable
    public static BlockPos resolvePosition(ServerPlayer observer, UUID targetUuid, MinecraftServer server,
                                           Map<UUID, PlayerDimensionPositions> positions) {
        ResourceKey<Level> dimension = DimensionUtil.resolve(observer);

        ServerPlayer target = server.getPlayerList().getPlayer(targetUuid);
        if (target != null && DimensionUtil.resolve(target).equals(dimension)) {
            return target.blockPosition();
        }

        PlayerDimensionPositions stored = positions.get(targetUuid);
        return stored != null ? stored.getPosition(dimension) : null;
    }

    @Nullable
    private static UUID pinnedFallback(ResolveRequest request, TrackerCondition condition) {
        if (request.pinnedFallback() == null || !condition.tracksSelectedTarget()) return null;
        UUID observer = request.observer().getUUID();
        UUID pinned = request.pinnedTargetLookup().apply(observer);
        if (pinned == null || pinned.equals(observer)) return null;
        return request.pinnedFallback().test(pinned) ? pinned : null;
    }

    private static List<ServerPlayer> matchCandidates(ResolveRequest request, TrackerCondition condition) {
        List<ServerPlayer> matching = new ArrayList<>();
        for (ServerPlayer candidate : request.candidatePool()) {
            if (candidate.getUUID().equals(request.observer().getUUID())) continue;
            if (condition.require() == null || condition.require().test(PredicateContext.of(candidate)).success()) {
                matching.add(candidate);
            }
        }
        return matching;
    }

    @Nullable
    private static ServerPlayer pick(ResolveRequest request, TrackerSort sort, List<ServerPlayer> matching) {
        if (matching.isEmpty()) return null;

        if (sort == TrackerSort.RANDOM) {
            for (ServerPlayer candidate : matching) {
                if (candidate.getUUID().equals(request.previousTarget())) return candidate;
            }
            return matching.get(request.observer().getRandom().nextInt(matching.size()));
        }

        // Distances across dimensions mean nothing, so only rank candidates in the observer's level
        ServerPlayer observer = request.observer();
        Comparator<ServerPlayer> byDistance = Comparator.comparingDouble(observer::distanceToSqr);
        return matching.stream()
            .filter(candidate -> candidate.level() == observer.level())
            .min(sort == TrackerSort.FURTHEST ? byDistance.reversed() : byDistance)
            .orElse(matching.getFirst());
    }
}
