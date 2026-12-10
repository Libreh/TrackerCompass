# TrackerCompass
Feature-rich Manhunt tracker compass mod for Fabric. Server-side only.

## Commands and permissions

| Command | Permission | Description |
|---|---|---|
| `/trackercompass` | `trackercompass.tracker` | Toggles the tracker compass |
| `/trackercompass <player>` | `trackercompass.tracker` | Tracks the named player |
| `/trackercompass reload` | `trackercompass.reload` (op level 3) | Reloads the config |
| `/tracker`, `/compass`, `/hunt` | `trackercompass.tracker` | Aliases that toggle or track |

## Configuration
The config file is at `config/trackercompass.json`. Old configs are upgraded automatically when the server starts.
```json5
{
  // Used for upgrading old configs, don't change it
  "config_version": 2,
  // Ticks between compass updates (10 = 0.5s)
  "update_ticks": 10,
  // Give players a tracker compass automatically when they join
  "give_compass_by_default": false,
  // Text for ${offline} when the target is offline. Supports formatting tags
  "offline_text": "Offline ",
  "actionbar": {
    // Show the tracking line above the hotbar
    "enabled": true,
    // Only show it while holding the compass
    "hold_compass": true,
    // Text used by conditions that don't set their own "actionbar"
    "text": "${player}<red>${offline} <gray>${distance}m <aqua>${arrow} ${dimension}"
  },
  "dimensions": {
    // Also show ${dimension} when the target is in the same dimension as you
    "show_same": false,
    // Color for each dimension in ${dimension}
    "colors": {
      "minecraft:overworld": "<green>",
      "minecraft:the_nether": "<red>",
      "minecraft:the_end": "<light_purple>"
    }
  },
  // Rules for picking a target, see below
  "conditions": [
    {
      "require": { "type": "trackercompass:selected" }
    }
  ],
  "gui": {
    // Right-click the compass to open the player selection GUI
    "enabled": true,
    // GUI title
    "title": "Track Player",
    // Also list offline players
    "show_offline_players": true,
    // Name of each player head
    "player_name": "<white>${player}",
    // Lore under each player head, one string per line
    "player_lore": [
      "<red>${offline}",
      "${dimension}",
      "<gray>${distance}m",
      "<yellow>Click to track"
    ]
  },
  "manual_tracking": {
    // Only update the compass when it's right-clicked, see below
    "enabled": false,
    // Ticks before a player can right-click again (100 = 5s), 0 for no limit
    "cooldown_ticks": 100,
    // Chat message after each right-click. Supports the placeholders below, "" to hide it
    "message": "<gold>Tracking ${player}",
    // Chat message when right-clicking too soon. ${seconds} is the time left, "" to hide it
    "cooldown_message": "<red>You can track again in ${seconds}s"
  }
}
```

### Manual tracking
By default the compass follows its target on its own. With `manual_tracking.enabled`, it only points at where the target was the last time you right-clicked it, and the action bar shows the distance and direction to that spot. Right-clicking sends `message` in chat and starts the cooldown, shown on the compass like a vanilla item cooldown.

Sneak and right-click to open the player selection GUI instead, or just right-click when there's nobody to track yet. The saved spot only applies in the dimension you clicked in, so you need to right-click again after changing dimension.

### Conditions
Conditions decide who the compass points at. They're checked from top to bottom, and the first one that matches anyone wins.
```json5
{
  // (Optional) Who can be tracked. Leave it out to match anyone. Uses Predicate API,
  // see https://github.com/Patbox/PredicateAPI/blob/master/BUILTIN.md
  "require": { "type": "..." },
  // (Optional) Which match to pick: "nearest" (default), "furthest" or "random".
  // Random keeps its pick until that player stops matching
  "sort": "nearest",
  // (Optional) Action bar text while this condition is active. Leave it out to use
  // "actionbar.text", or set it to "" to hide the action bar
  "actionbar": "..."
}
```

The tracking player is never a candidate. `nearest` and `furthest` only rank players in your dimension, and fall back to the first match when nobody else is there.

TrackerCompass adds one predicate type:

| Type | Matches |
|---|---|
| `trackercompass:selected` | The player you picked in the GUI or with `/trackercompass <player>`. If they're offline, the compass points at their last known position |

For example, track your selected player first, and the nearest player in survival otherwise:
```json5
"conditions": [
  { "require": { "type": "trackercompass:selected" } },
  {
    "require": { "type": "entity", "value": { "type_specific/player": { "gamemode": ["survival"] } } },
    "actionbar": "<gold>Nearest: ${player} <gray>${distance}m"
  }
]
```

## Placeholders
Available in `actionbar.text`, condition `actionbar` overrides, `gui.player_name`, `gui.player_lore` and `manual_tracking.message`:

| Placeholder | Resolves to |
|---|---|
| `${player}` | Target's name |
| `${offline}` | `offline_text` when the target is offline, empty otherwise |
| `${online}` | `Online` when the target is online, empty otherwise |
| `${dimension}` | Target's colored dimension name, empty in your own dimension unless `dimensions.show_same` is on. Offline targets show their last known dimension |
| `${distance}` | Distance in blocks to the target |
| `${arrow}` | Arrow (↑, ↗, →, ↘, ↓, ↙, ←, ↖) pointing at the target |

To hide one, remove it from the text.

[Placeholder API](https://placeholders.pb4.eu/user/default-placeholders/) placeholders use `%namespace:name%`. `%player:...%` refers to the player holding the compass. Every `player:` placeholder is also available as `target:` for the tracked player, like `%target:name%` or `%target:health%`. `target:` placeholders currently only work in the action bar.

## Format strings
All texts are parsed by [Placeholder API](https://placeholders.pb4.eu/user/general/), so everything documented there works:

- [Default placeholders](https://placeholders.pb4.eu/user/default-placeholders/) like `%player:name%`, or `%target:name%` for the tracked player
- [Mod-registered placeholders](https://placeholders.pb4.eu/user/mod-placeholders/)
- [QuickText tags](https://placeholders.pb4.eu/user/quicktext/) like `<red>` or `<hover show_text 'x'>`
- [Simplified Text Format tags](https://placeholders.pb4.eu/user/text-format/)

## For developers
The tracking logic lives in a separate `trackercompass-api` module, so other mods can build their own tracker on it (ManhuntDev uses it this way). It isn't on a public Maven yet: run `./gradlew :trackercompass-api:publishToMavenLocal` on the branch for your Minecraft version, then:
```groovy
repositories {
    mavenLocal()
}

dependencies {
    modImplementation include("me.libreh:trackercompass-api:0.1.0+26.3")
}
```
It also needs [Predicate API](https://github.com/Patbox/PredicateAPI) and [Placeholder API](https://github.com/Patbox/TextPlaceholderAPI) at runtime.

### Marking your compass
```java
TrackerCompassRegistry.register(MyItems::isTracker);
```
Registered items can't be dropped, put in item frames, bundles or allays, or traded away.

### Picking a target
```java
var result = TrackerTargetResolver.resolve(new TrackerTargetResolver.ResolveRequest(
    hunter,
    conditions,              // List<TrackerCondition>, in order
    candidates,              // who may be tracked, e.g. online runners
    savedData::getSelected,  // hunter UUID -> selected target UUID
    previousTarget           // (optional) last target, keeps random sorting stable
));
result.ifPresent(r -> {
    BlockPos pos = TrackerTargetResolver.resolvePosition(hunter, r.target().getUUID(), server, positions);
    CompassHelper.pointToTarget(hunter, DimensionUtil.resolve(hunter), pos, MyItems::isTracker);
});
```
`resolvePosition` returns the live position in the hunter's dimension, or the last stored one from your `Map<UUID, PlayerDimensionPositions>`.

### Conditions in your config
- Call `SelectedTargetPredicate.register()` in `onInitialize`, before your config loads.
- Serialize `MinecraftPredicate` with Predicate API's `GsonPredicateSerializer`.
- Run `TrackerCondition.migrateLegacy(json.get("your_key"))` on the raw JSON before deserializing, so configs from 0.1.0 (with `id`, `priority`, `enabled`) keep working.
- Register your own predicate types with `TrackerConditionRegistry.register(id, codec)`.

### Placeholders
Call `TargetPlaceholders.register()` in `onInitialize` to add the `target:` placeholders, then resolve text inside `TargetPlaceholders.withTarget(target, () -> ...)` so they point at that player.

### Other helpers
- `DimensionUtil`: dimension names and colors. `setResolver` lets you map custom worlds (like per-game copies) to the vanilla dimension they stand in for.
- `DirectionArrow.calculate(player, pos)`: the arrow used by `${arrow}`.
- `CompassHelper`: give, remove and point tracker compasses, or check if a player is holding one.
- `ActionBarRenderer`: sends the action bar line, honoring the hold-compass setting.
- `TrackerCompassEvents.onHotbarSwitch`: fires when a player changes hotbar slot.
