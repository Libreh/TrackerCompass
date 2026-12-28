package me.libreh.trackercompass.integration;

import me.libreh.trackercompass.TrackerCompass;
import me.libreh.worldreset.api.PlayerResetEvents;
import me.libreh.worldreset.api.WorldResetEvents;

public final class WorldResetIntegration {
    private WorldResetIntegration() {}

    public static void register() {
        PlayerResetEvents.AFTER_PLAYER_RESET.register(TrackerCompass::syncCompass);
        WorldResetEvents.AFTER_WORLD_RESET.register(TrackerCompass::onWorldReset);
    }
}
