package dev.payday.config;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Keeps on-disk config/messages aligned with the jar. Major version bumps replace with a clean file.
 */
public final class ConfigUpdater {

    public static final int CONFIG_VERSION = 5;

    private ConfigUpdater() {
    }

    public static void updateConfig(JavaPlugin plugin) {
        File file = new File(plugin.getDataFolder(), "config.yml");
        if (!file.exists()) {
            plugin.saveDefaultConfig();
            plugin.reloadConfig();
            return;
        }

        YamlConfiguration user = YamlConfiguration.loadConfiguration(file);
        int before = user.getInt("config-version", 0);
        if (before < CONFIG_VERSION) {
            replaceWithCleanDefaults(plugin, file, "config.yml", before);
            plugin.reloadConfig();
            return;
        }

        YamlConfiguration defaults = loadJarYaml(plugin, "config.yml");
        if (defaults == null) {
            plugin.reloadConfig();
            return;
        }
        boolean changed = mergeMissing(user, defaults, "");
        if (changed) {
            try {
                user.save(file);
                plugin.getLogger().info("Merged new keys into config.yml.");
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
        int configVersion = plugin.getConfig().getInt("config-version", 0);

        if (!target.exists()) {
            plugin.saveResource(resource, false);
            return;
        }

        // After a clean config reset, refresh message packs once as well
        if (configVersion >= CONFIG_VERSION) {
            YamlConfiguration user = YamlConfiguration.loadConfiguration(target);
            String active = user.getString("status-active", "");
            if (user.contains("status-afk")
                    || user.contains("status-mode-interval")
                    || user.getString("payout", "").contains("Payday!")
                    || active.contains("Gesamt")
                    || active.contains("Total credited")) {
                backup(plugin, target, language + ".yml.bak-v" + (configVersion - 1));
                plugin.saveResource(resource, true);
                plugin.getLogger().info("Replaced messages/" + language + ".yml with clean defaults.");
                return;
            }
        }

        YamlConfiguration user = YamlConfiguration.loadConfiguration(target);
        YamlConfiguration defaults = loadJarYaml(plugin, resource);
        if (defaults == null) {
            return;
        }
        boolean changed = mergeMissing(user, defaults, "");
        // Keep chat styling in sync with jar defaults during WIP
        for (String key : defaults.getKeys(false)) {
            String next = defaults.getString(key);
            if (next != null && !next.equals(user.getString(key))) {
                user.set(key, next);
                changed = true;
            }
        }
        for (String obsolete : new String[] {
                "status-afk",
                "status-active-now",
                "status-exempt",
                "status-hint",
                "status-mode-interval",
                "status-mode-levels"
        }) {
            if (user.contains(obsolete)) {
                user.set(obsolete, null);
                changed = true;
            }
        }
        if (changed) {
            try {
                user.save(target);
                plugin.getLogger().info("Updated messages/" + language + ".yml.");
            } catch (IOException exception) {
                plugin.getLogger().log(Level.SEVERE, "Failed to update messages/" + language + ".yml", exception);
            }
        }
    }

    private static void replaceWithCleanDefaults(JavaPlugin plugin, File file, String resource, int before) {
        backup(plugin, file, "config.yml.bak-v" + before);
        plugin.saveResource(resource, true);
        plugin.getLogger().info("Replaced config.yml with clean defaults (version "
                + before + " → " + CONFIG_VERSION + "). Backup: config.yml.bak-v" + before);
    }

    private static void backup(JavaPlugin plugin, File file, String backupName) {
        try {
            File backup = new File(file.getParentFile(), backupName);
            Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not backup " + file.getName(), exception);
        }
    }

    private static YamlConfiguration loadJarYaml(JavaPlugin plugin, String path) {
        InputStream stream = plugin.getResource(path);
        if (stream == null) {
            return null;
        }
        return YamlConfiguration.loadConfiguration(new InputStreamReader(stream, StandardCharsets.UTF_8));
    }

    static boolean mergeMissing(ConfigurationSection user, ConfigurationSection defaults, String pathPrefix) {
        boolean changed = false;
        Set<String> keys = defaults.getKeys(false);
        for (String key : keys) {
            if (defaults.isConfigurationSection(key)) {
                ConfigurationSection defaultSection = defaults.getConfigurationSection(key);
                if (defaultSection == null) {
                    continue;
                }
                if (!user.isConfigurationSection(key)) {
                    if (user.contains(key)) {
                        continue;
                    }
                    user.createSection(key);
                    changed = true;
                }
                ConfigurationSection userSection = user.getConfigurationSection(key);
                if (userSection != null) {
                    changed |= mergeMissing(userSection, defaultSection, pathPrefix);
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
                + ", mode=" + config.getString("mode", "interval")
                + ", economy.provider=" + config.getString("economy.provider", "vault"));
    }
}
