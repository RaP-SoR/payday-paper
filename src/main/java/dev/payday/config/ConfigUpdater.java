package dev.payday.config;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Merges missing keys from jar defaults into on-disk YAML without overwriting user values.
 */
public final class ConfigUpdater {

    public static final int CONFIG_VERSION = 4;

    private ConfigUpdater() {
    }

    public static void updateConfig(JavaPlugin plugin) {
        plugin.saveDefaultConfig();
        File file = new File(plugin.getDataFolder(), "config.yml");
        YamlConfiguration user = YamlConfiguration.loadConfiguration(file);
        YamlConfiguration defaults = loadJarYaml(plugin, "config.yml");
        if (defaults == null) {
            return;
        }

        int before = user.getInt("config-version", 0);
        boolean changed = mergeMissing(user, defaults, "");
        if (user.getInt("config-version", 0) < CONFIG_VERSION) {
            user.set("config-version", CONFIG_VERSION);
            changed = true;
        }

        // Drop obsolete millis-only afk key noise is fine to keep; migrate storage comments via new keys only
        if (changed) {
            try {
                user.save(file);
                plugin.getLogger().info("Updated config.yml (version " + before + " → " + CONFIG_VERSION + ").");
            } catch (IOException exception) {
                plugin.getLogger().log(Level.SEVERE, "Failed to write updated config.yml", exception);
            }
        }
        plugin.reloadConfig();
    }

    public static void updateMessages(JavaPlugin plugin, String language) {
        File folder = new File(plugin.getDataFolder(), "messages");
        if (!folder.exists() && !folder.mkdirs()) {
            plugin.getLogger().warning("Could not create messages folder");
        }
        String resource = "messages/" + language + ".yml";
        File target = new File(folder, language + ".yml");
        if (!target.exists()) {
            plugin.saveResource(resource, false);
            return;
        }

        YamlConfiguration user = YamlConfiguration.loadConfiguration(target);
        YamlConfiguration defaults = loadJarYaml(plugin, resource);
        if (defaults == null) {
            return;
        }
        boolean changed = mergeMissing(user, defaults, "");
        // Keep payout styling in sync with the jar (amount color / wording)
        for (String key : new String[] {"payout", "payout-level"}) {
            String next = defaults.getString(key);
            if (next != null && !next.equals(user.getString(key))) {
                user.set(key, next);
                changed = true;
            }
        }
        if (changed) {
            try {
                user.save(target);
                plugin.getLogger().info("Updated messages/" + language + ".yml with new keys.");
            } catch (IOException exception) {
                plugin.getLogger().log(Level.SEVERE, "Failed to update messages/" + language + ".yml", exception);
            }
        }
    }

    private static YamlConfiguration loadJarYaml(JavaPlugin plugin, String path) {
        InputStream stream = plugin.getResource(path);
        if (stream == null) {
            return null;
        }
        return YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
    }

    /**
     * Copies keys that exist in defaults but are missing in user. Nested sections included.
     */
    static boolean mergeMissing(ConfigurationSection user, ConfigurationSection defaults, String pathPrefix) {
        boolean changed = false;
        Set<String> keys = defaults.getKeys(false);
        for (String key : keys) {
            String path = pathPrefix.isEmpty() ? key : pathPrefix + "." + key;
            if (defaults.isConfigurationSection(key)) {
                ConfigurationSection defaultSection = defaults.getConfigurationSection(key);
                if (defaultSection == null) {
                    continue;
                }
                if (!user.isConfigurationSection(key)) {
                    if (user.contains(key)) {
                        // User has a scalar where we expect a section — skip to avoid clobbering
                        continue;
                    }
                    user.createSection(key);
                    changed = true;
                }
                ConfigurationSection userSection = user.getConfigurationSection(key);
                if (userSection != null) {
                    changed |= mergeMissing(userSection, defaultSection, path);
                }
                continue;
            }
            if (!user.contains(key)) {
                user.set(key, defaults.get(key));
                changed = true;
            }
        }
        return changed;
    }

    public static void logSummary(Logger logger, FileConfiguration config) {
        logger.info("Config version: " + config.getInt("config-version", 0)
                + ", storage=" + config.getString("storage.type", "yaml")
                + ", afk.mode=" + config.getString("afk.mode", "both")
                + ", economy.provider=" + config.getString("economy.provider", "vault"));
    }
}
