package com.ironcompanion.plugin;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup("ironman-companion")
public interface IronmanCompanionBridgeConfig extends Config {
    @ConfigItem(
        keyName = "outputPath",
        name = "Snapshot file",
        description = "Where the JSON snapshot is written (a leading ~ means your home directory)",
        position = 1
    )
    default String outputPath() {
        return "~/.runelite/ironman-companion/state.json";
    }

    @ConfigItem(
        keyName = "intervalSeconds",
        name = "Write interval (seconds)",
        description = "How often the snapshot is refreshed while logged in",
        position = 2
    )
    default int intervalSeconds() {
        return 5;
    }
}
