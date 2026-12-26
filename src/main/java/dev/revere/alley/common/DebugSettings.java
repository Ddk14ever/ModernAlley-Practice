package dev.revere.alley.common;

import dev.revere.alley.AlleyPlugin;
import dev.revere.alley.core.config.ConfigService;
import org.bukkit.configuration.file.FileConfiguration;

/** Reads opt-in diagnostic switches from settings.yml. */
public final class DebugSettings {
    private DebugSettings() {
    }

    public static boolean isEnabled(String path) {
        ConfigService configs = AlleyPlugin.getInstance().getService(ConfigService.class);
        if (configs == null) return false;
        FileConfiguration settings = configs.getSettingsConfig();
        return settings != null && settings.getBoolean(path, false);
    }
}
