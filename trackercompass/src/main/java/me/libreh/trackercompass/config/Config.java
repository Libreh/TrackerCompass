package me.libreh.trackercompass.config;

import me.libreh.trackercompass.api.SelectedTargetPredicate;
import me.libreh.trackercompass.api.TrackerCondition;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Config {
    public static final int VERSION = 2;

    public int configVersion = VERSION;
    public int updateTicks = 10;
    public boolean giveCompassByDefault = false;
    public String offlineText = "Offline ";
    public Actionbar actionbar = new Actionbar();
    public Dimensions dimensions = new Dimensions();
    public List<TrackerCondition> conditions = new ArrayList<>(List.of(
        new TrackerCondition(SelectedTargetPredicate.INSTANCE, null)
    ));
    public Gui gui = new Gui();
    public ManualTracking manualTracking = new ManualTracking();

    public static class ManualTracking {
        public boolean enabled = false;
        public int cooldownTicks = 100;
        public String message = "<gold>Tracking ${player}";
        public String cooldownMessage = "<red>You can track again in ${seconds}s";
    }

    public static class Actionbar {
        public boolean enabled = true;
        public boolean holdCompass = true;
        public String text = "${player}<red>${offline} <gray>${distance}m <aqua>${arrow} ${dimension}";
    }

    public static class Dimensions {
        public boolean showSame = false;
        public Map<String, String> colors = new LinkedHashMap<>();

        {
            colors.put("minecraft:overworld", "<green>");
            colors.put("minecraft:the_nether", "<red>");
            colors.put("minecraft:the_end", "<light_purple>");
        }
    }

    public static class Gui {
        public boolean enabled = true;
        public String title = "Track Player";
        public boolean showOfflinePlayers = true;
        public String playerName = "<white>${player}";
        public List<String> playerLore = new ArrayList<>(List.of(
            "<red>${offline}",
            "${dimension}",
            "<gray>${distance}m",
            "<yellow>Click to track"
        ));
    }
}
