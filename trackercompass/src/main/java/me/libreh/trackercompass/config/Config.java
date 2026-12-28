package me.libreh.trackercompass.config;

import me.libreh.trackercompass.api.SelectedTargetPredicate;
import me.libreh.trackercompass.api.TrackerCondition;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Config {
    public static final int VERSION = 4;

    public int configVersion = VERSION;
    public Compass compass = new Compass();
    public List<TrackerCondition> conditions = new ArrayList<>(List.of(
        new TrackerCondition(SelectedTargetPredicate.INSTANCE, null)
    ));
    public Actionbar actionbar = new Actionbar();
    public Placeholders placeholders = new Placeholders();
    public Gui gui = new Gui();
    public ManualTracking manualTracking = new ManualTracking();

    public static class Compass {
        public boolean giveByDefault = false;
        public int updateTicks = 10;
    }

    public static class ManualTracking {
        public boolean enabled = false;
        public int cooldownTicks = 100;
        public String message = "<yellow>Tracking ${player}";
        public String cooldownMessage = "<red>You can track again in ${seconds}s";
    }

    public static class Actionbar {
        public boolean enabled = true;
        public boolean holdToShow = true;
        public String text = "${player} <red>${offline}<gray>${distance}m <aqua>${arrow} ${dimension}";
    }

    public static class Placeholders {
        public String offline = "Offline ";
        public Dimension dimension = new Dimension();
    }

    public static class Dimension {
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
