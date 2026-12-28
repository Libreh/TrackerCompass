package me.libreh.trackercompass.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import me.libreh.trackercompass.api.TrackerCondition;

import java.util.function.UnaryOperator;

final class ConfigMigration {
    private ConfigMigration() {}

    static void migrate(JsonObject json) {
        int version = json.get("config_version") instanceof JsonPrimitive value ? value.getAsInt() : 1;
        if (version < 2) toV2(json);
        if (version < 3) toV3(json);
        if (version < 4) toV4(json);
        if (version < Config.VERSION) json.addProperty("config_version", Config.VERSION);
    }

    private static void toV4(JsonObject json) {
        JsonElement offline = group(json, "placeholders").get("offline");
        if (offline != null && !offline.equals(new JsonPrimitive("Offline "))) return;

        UnaryOperator<String> moveSpace = text -> text.replace("${player}<red>${offline} ", "${player} <red>${offline}");
        rewrite(group(json, "actionbar"), "text", moveSpace);
        if (json.get("conditions") instanceof JsonArray conditions) {
            for (JsonElement condition : conditions) {
                if (condition instanceof JsonObject entry) {
                    rewrite(entry, "actionbar", moveSpace);
                    rewrite(entry, "actionbar_format", moveSpace);
                }
            }
        }
    }

    private static void toV3(JsonObject json) {
        JsonObject compass = group(json, "compass");
        move(json, "give_compass_by_default", compass, "give_by_default");
        move(json, "update_ticks", compass, "update_ticks");

        JsonObject actionbar = group(json, "actionbar");
        move(actionbar, "hold_compass", actionbar, "hold_to_show");

        JsonObject placeholders = group(json, "placeholders");
        move(json, "offline_text", placeholders, "offline");
        move(json, "dimensions", placeholders, "dimension");
    }

    private static void toV2(JsonObject json) {
        move(json, "compass_update_ticks", json, "update_ticks");

        JsonObject actionbar = group(json, "actionbar");
        move(json, "action_bar_info", actionbar, "enabled");
        move(json, "hold_compass_for_action_bar", actionbar, "hold_compass");
        move(json, "only_show_when_holding_compass", actionbar, "hold_compass");

        JsonObject dimensions = group(json, "dimensions");
        move(json, "show_same_dimension", dimensions, "show_same");
        move(json, "dimension_colors", dimensions, "colors");

        move(json, "tracker_conditions", json, "conditions");
        TrackerCondition.migrateLegacy(json.get("conditions"));
        if (json.get("conditions") instanceof JsonArray conditions) {
            for (JsonElement condition : conditions) {
                if (condition instanceof JsonObject entry && !entry.has("actionbar") && !entry.has("actionbar_format")) {
                    entry.addProperty("actionbar", "");
                }
            }
        }

        JsonObject gui = group(json, "gui");
        move(json, "enable_tracker_gui", gui, "enabled");
        move(json, "gui_title", gui, "title");
        move(json, "show_offline_players", gui, "show_offline_players");
        move(json, "show_offline_players_in_gui", gui, "show_offline_players");
        move(json, "player_title", gui, "player_name");
        move(json, "player_lore_lines", gui, "player_lore");

        json.remove("show_distance");
        boolean hideArrow = isFalse(json.remove("show_direction_arrow"));
        boolean hideDimension = isFalse(json.remove("show_dimension"));
        if (hideArrow || hideDimension) {
            UnaryOperator<String> strip = text -> {
                if (hideArrow) text = text.replace("${arrow}", "");
                if (hideDimension) text = text.replace("${dimension}", "");
                return text;
            };
            if (json.get("conditions") instanceof JsonArray conditions) {
                for (JsonElement condition : conditions) {
                    if (condition instanceof JsonObject entry) {
                        rewrite(entry, "actionbar", strip);
                        rewrite(entry, "actionbar_format", strip);
                    }
                }
            }
            rewrite(gui, "player_name", strip);
            if (gui.get("player_lore") instanceof JsonArray lore) {
                for (int i = 0; i < lore.size(); i++) {
                    if (lore.get(i) instanceof JsonPrimitive line && line.isString()) {
                        lore.set(i, new JsonPrimitive(strip.apply(line.getAsString())));
                    }
                }
            }
        }
    }

    private static JsonObject group(JsonObject json, String key) {
        if (json.get(key) instanceof JsonObject existing) return existing;
        JsonObject created = new JsonObject();
        json.add(key, created);
        return created;
    }

    private static void move(JsonObject from, String oldKey, JsonObject to, String newKey) {
        JsonElement value = from.remove(oldKey);
        if (value != null && !to.has(newKey)) to.add(newKey, value);
    }

    private static void rewrite(JsonObject json, String key, UnaryOperator<String> transform) {
        if (json.get(key) instanceof JsonPrimitive value && value.isString()) {
            json.addProperty(key, transform.apply(value.getAsString()));
        }
    }

    private static boolean isFalse(JsonElement value) {
        return value instanceof JsonPrimitive primitive && primitive.isBoolean() && !primitive.getAsBoolean();
    }
}
