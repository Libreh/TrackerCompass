package me.libreh.trackercompass.api;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.annotations.SerializedName;
import eu.pb4.predicate.api.MinecraftPredicate;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public record TrackerCondition(
    @SerializedName(value = "require", alternate = "condition") @Nullable MinecraftPredicate require,
    @Nullable TrackerSort sort,
    @SerializedName(value = "actionbar", alternate = "actionbar_format") @Nullable String actionbarFormat
) {
    public TrackerCondition(@Nullable MinecraftPredicate require, @Nullable String actionbarFormat) {
        this(require, null, actionbarFormat);
    }

    public boolean tracksSelectedTarget() {
        return require instanceof SelectedTargetPredicate;
    }

    public static void migrateLegacy(@Nullable JsonElement conditions) {
        if (conditions == null || !conditions.isJsonArray()) return;
        JsonArray array = conditions.getAsJsonArray();

        List<JsonObject> entries = new ArrayList<>();
        for (JsonElement element : array) {
            if (!element.isJsonObject()) return;
            entries.add(element.getAsJsonObject());
        }

        entries.sort(Comparator.comparingInt(TrackerCondition::legacyPriority).reversed());
        array.asList().clear();
        for (JsonObject entry : entries) {
            JsonElement enabled = entry.remove("enabled");
            if (enabled != null && enabled.isJsonPrimitive() && !enabled.getAsBoolean()) continue;

            if (entry.get("require") instanceof JsonObject require && isType(require, "trackercompass:nearest")) entry.remove("require");
            if (entry.get("condition") instanceof JsonObject condition && isType(condition, "trackercompass:nearest")) entry.remove("condition");

            JsonElement id = entry.remove("id");
            entry.remove("priority");
            if (id != null && id.isJsonPrimitive() && id.getAsString().equals("selected_target")) {
                entry.remove("condition");
                JsonObject require = new JsonObject();
                require.addProperty("type", SelectedTargetPredicate.ID.toString());
                entry.add("require", require);
            }
            array.add(entry);
        }
    }

    private static boolean isType(JsonObject predicate, String type) {
        JsonElement value = predicate.get("type");
        return value != null && value.isJsonPrimitive() && value.getAsString().equals(type);
    }

    private static int legacyPriority(JsonObject entry) {
        JsonElement priority = entry.get("priority");
        return priority != null && priority.isJsonPrimitive() ? priority.getAsInt() : 0;
    }
}
