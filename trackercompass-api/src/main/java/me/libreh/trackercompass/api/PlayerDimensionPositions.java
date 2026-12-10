package me.libreh.trackercompass.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class PlayerDimensionPositions {
    private static final Codec<Map<Identifier, BlockPos>> MAP_CODEC = Codec.unboundedMap(Identifier.CODEC, BlockPos.CODEC);
    private static final Codec<PlayerDimensionPositions> FULL_CODEC = RecordCodecBuilder.create(instance -> instance.group(
        MAP_CODEC.fieldOf("positions").forGetter(PlayerDimensionPositions::toLocationMap),
        Identifier.CODEC.optionalFieldOf("last").forGetter(p -> Optional.ofNullable(p.lastDimension).map(ResourceKey::identifier))
    ).apply(instance, (map, last) -> {
        var pdp = fromLocationMap(map);
        last.ifPresent(id -> pdp.lastDimension = ResourceKey.create(Registries.DIMENSION, id));
        return pdp;
    }));
    public static final Codec<PlayerDimensionPositions> CODEC = Codec.withAlternative(FULL_CODEC,
        MAP_CODEC.xmap(PlayerDimensionPositions::fromLocationMap, PlayerDimensionPositions::toLocationMap));

    private final Map<ResourceKey<Level>, BlockPos> positions;
    @Nullable
    private ResourceKey<Level> lastDimension;

    public PlayerDimensionPositions() {
        this.positions = new HashMap<>();
    }

    public PlayerDimensionPositions(Map<ResourceKey<Level>, BlockPos> positions) {
        this.positions = new HashMap<>(positions);
    }

    private static PlayerDimensionPositions fromLocationMap(Map<Identifier, BlockPos> map) {
        var pdp = new PlayerDimensionPositions();
        map.forEach((loc, pos) -> pdp.positions.put(ResourceKey.create(Registries.DIMENSION, loc), pos));
        return pdp;
    }

    private Map<Identifier, BlockPos> toLocationMap() {
        var map = new LinkedHashMap<Identifier, BlockPos>();
        positions.forEach((key, pos) -> map.put(key.identifier(), pos));
        return map;
    }

    public void setPosition(ResourceKey<Level> dimension, BlockPos pos) {
        positions.put(dimension, pos);
        lastDimension = dimension;
    }

    @Nullable
    public ResourceKey<Level> getLastDimension() {
        return lastDimension;
    }

    public BlockPos getPosition(ResourceKey<Level> dimension) {
        return positions.get(dimension);
    }

    public Map<ResourceKey<Level>, BlockPos> getPositions() {
        return Collections.unmodifiableMap(positions);
    }

    public void clear() {
        positions.clear();
        lastDimension = null;
    }
}
